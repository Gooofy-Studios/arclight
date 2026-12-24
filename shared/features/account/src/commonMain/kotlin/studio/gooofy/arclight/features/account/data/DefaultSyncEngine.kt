package studio.gooofy.arclight.features.account.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.storage.PendingEdits
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.core.storage.SyncItemKey
import studio.gooofy.arclight.features.account.domain.Account
import studio.gooofy.arclight.features.account.domain.AccountCrypto
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.domain.Exported
import studio.gooofy.arclight.features.account.domain.SyncBackend
import studio.gooofy.arclight.features.account.domain.SyncChoices
import studio.gooofy.arclight.features.account.domain.SyncCipher
import studio.gooofy.arclight.features.account.domain.SyncCollection
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.features.account.domain.SyncProgress
import studio.gooofy.arclight.features.account.domain.SyncRow
import studio.gooofy.arclight.features.account.domain.SyncUpload
import kotlin.time.Clock
import kotlin.time.Instant

class DefaultSyncEngine(
    private val accounts: AccountRepository,
    private val pro: ProAccess,
    private val backend: SyncBackend?,
    private val crypto: AccountCrypto,
    private val collections: List<SyncCollection>,
    private val choices: SyncChoices,
    private val edits: PendingEdits,
    private val store: PreferenceStore,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : SyncEngine {
    private val mutex = Mutex()
    private var active: Account? = null
    private val _progress = MutableStateFlow<SyncProgress?>(null)

    override val progress: StateFlow<SyncProgress?> = _progress.asStateFlow()

    @OptIn(FlowPreview::class)
    override fun start() {
        if (backend == null) return
        scope.launch {
            combine(accounts.account, pro.isPro) { account, isPro -> account.takeIf { isPro } }
                .distinctUntilChanged()
                .collectLatest { account ->
                    active = account
                    if (account == null) return@collectLatest
                    prepare(account)
                    sync()
                    edits.edits.drop(1).filter { it.isNotEmpty() }.debounce(PUSH_DELAY_MS).collect { sync() }
                }
        }
        scope.launch { rejoinTurnedOnGroups() }
        scope.launch { signOutIfDeleted() }
    }

    override fun resume() {
        scope.launch {
            signOutIfDeleted()
            sync()
        }
    }

    private suspend fun signOutIfDeleted() {
        try {
            accounts.signOutIfDeleted()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    override suspend fun sync() {
        val account = active ?: return
        val backend = backend ?: return
        val vaultKey = accounts.vaultKey() ?: return
        mutex.withLock {
            try {
                _progress.value = SyncProgress(done = 0, total = 0)
                renewAccess(backend)
                val cipher = crypto.syncCipher(vaultKey)
                pull(backend, cipher)
                push(backend, cipher, account)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                _progress.value = null
            }
        }
    }

    private fun prepare(account: Account) {
        if (store.getString(ACCOUNT_KEY) == account.userId) return
        store.putString(ACCOUNT_KEY, account.userId)
        store.putString(ACCESS_KEY, "")
        catchUp(collections)
    }

    private suspend fun rejoinTurnedOnGroups() {
        var previous = choices.enabled.value
        choices.enabled.collect { enabled ->
            val turnedOn = enabled - previous
            previous = enabled
            if (turnedOn.isEmpty() || active == null) return@collect
            catchUp(collections.filter { it.group in turnedOn })
            sync()
        }
    }

    private fun catchUp(rejoining: List<SyncCollection>) {
        store.putString(CURSOR_KEY, "")
        edits.include(rejoining.flatMap { collection -> collection.localKeys().map { SyncItemKey(collection.name, it) } })
    }

    private fun enabled(name: String): SyncCollection? =
        collections.firstOrNull { it.name == name }?.takeIf { it.group in choices.enabled.value }

    private suspend fun renewAccess(backend: SyncBackend) {
        val paidUntil = store.getString(ACCESS_KEY)?.toLongOrNull() ?: 0
        if (now() >= paidUntil) store.putString(ACCESS_KEY, backend.renewAccess().toString())
    }

    private suspend fun pull(backend: SyncBackend, cipher: SyncCipher) {
        collections.forEach { it.retry() }
        val rows = backend.pull(store.getString(CURSOR_KEY)?.ifEmpty { null })
        _progress.value = SyncProgress(done = 0, total = rows.size + edits.edits.value.size)
        rows.forEach {
            apply(it, cipher)
            advance(1)
        }
        rows.lastOrNull()?.let { store.putString(CURSOR_KEY, it.updatedAt) }
    }

    private suspend fun apply(row: SyncRow, cipher: SyncCipher) {
        val collection = enabled(row.collection) ?: return
        val payload = runCatching { json.decodeFromString(Payload.serializer(), cipher.open(row.payload)) }.getOrNull() ?: return
        val key = SyncItemKey(row.collection, payload.key)
        val editedAt = edits.edits.value[key]
        if (editedAt != null && editedAt > Instant.parse(row.updatedAt).toEpochMilliseconds()) return
        collection.apply(payload.key, payload.value.takeUnless { row.deleted })
        editedAt?.let { edits.settled(key, it) }
    }

    private suspend fun push(backend: SyncBackend, cipher: SyncCipher, account: Account) {
        val pending = edits.edits.value
        if (pending.isEmpty()) return
        val uploads = pending.keys.mapNotNull { upload(it, cipher) }
        if (uploads.isNotEmpty()) backend.push(account.userId, uploads)
        pending.forEach { (key, editedAt) -> edits.settled(key, editedAt) }
        advance(pending.size)
    }

    private fun advance(steps: Int) {
        _progress.update { current -> current?.let { it.copy(done = minOf(it.done + steps, it.total)) } }
    }

    private fun upload(key: SyncItemKey, cipher: SyncCipher): SyncUpload? {
        val collection = enabled(key.collection) ?: return null
        val value = when (val exported = collection.export(key.key)) {
            is Exported.Present -> exported.value
            Exported.Absent -> null
            Exported.LocalOnly -> return null
        }
        val payload = cipher.seal(json.encodeToString(Payload.serializer(), Payload(key.key, value)))
        return SyncUpload(key.collection, cipher.itemKey(key.collection, key.key), payload, deleted = value == null)
    }

    @Serializable
    private data class Payload(val key: String, val value: String? = null)

    private companion object {
        const val ACCOUNT_KEY = "sync_account"
        const val ACCESS_KEY = "sync_paid_until"
        const val CURSOR_KEY = "sync_cursor"
        const val PUSH_DELAY_MS = 1_000L
        val json = Json { ignoreUnknownKeys = true }
    }
}
