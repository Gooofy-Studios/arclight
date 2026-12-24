package studio.gooofy.arclight.features.account.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.core.storage.PendingEdits
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SyncItemKey
import studio.gooofy.arclight.features.account.domain.Account
import studio.gooofy.arclight.features.account.domain.AccountCrypto
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.domain.Exported
import studio.gooofy.arclight.features.account.domain.SwitchAnswer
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
    private val active = MutableStateFlow<Account?>(null)
    private var finishing: Job? = null
    private val pushed = mutableMapOf<String, String>()
    private val isInFront = MutableStateFlow(false)
    private val _progress = MutableStateFlow<SyncProgress?>(null)
    private val _asksAboutSwitch = MutableStateFlow(false)
    private var switchAnswer = CompletableDeferred<SwitchAnswer>()

    override val progress: StateFlow<SyncProgress?> = _progress.asStateFlow()
    override val asksAboutSwitch: StateFlow<Boolean> = _asksAboutSwitch.asStateFlow()

    @OptIn(FlowPreview::class)
    override fun start() {
        if (backend == null) return
        scope.launch {
            combine(accounts.account, pro.isPro) { account, isPro -> account.takeIf { isPro } }
                .distinctUntilChanged()
                .collectLatest { account ->
                    active.value = null
                    if (account == null) return@collectLatest
                    prepare(backend, account)
                    active.value = account
                    sync()
                    launch { followRemoteChanges(backend, account) }
                    edits.edits.drop(1).filter { it.isNotEmpty() }.debounce(PUSH_DELAY_MS).collect { sync() }
                }
        }
        scope.launch { rejoinTurnedOnGroups() }
        scope.launch { signOutIfDeleted() }
    }

    @OptIn(FlowPreview::class)
    private suspend fun followRemoteChanges(backend: SyncBackend, account: Account) {
        isInFront.collectLatest { inFront ->
            if (inFront) backend.changes(account.userId).catch {}.debounce(PULL_DELAY_MS).collect { sync() }
        }
    }

    override fun resume() {
        isInFront.value = true
        scope.launch {
            signOutIfDeleted()
            sync()
        }
    }

    override fun pause() {
        isInFront.value = false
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
        trySync()
    }

    override suspend fun fetchServers(): Boolean {
        val backend = backend ?: throw AccountException(AccountError.Unavailable)
        backend.renewAccess()
        withTimeoutOrNull(START_WAIT_MS) { active.combine(asksAboutSwitch) { account, asks -> account != null || asks }.first { it } }
            ?: throw AccountException(AccountError.Unknown)
        active.first { it != null }
        if (!trySync()) throw AccountException(AccountError.Unknown)
        withTimeoutOrNull(CONNECT_WAIT_MS) { finishing?.join() }
        return collections.any { it.name == SessionStore.COLLECTION && it.heldKeys().isNotEmpty() }
    }

    private suspend fun trySync(): Boolean {
        val account = active.value ?: return false
        val backend = backend ?: return false
        val vaultKey = accounts.vaultKey() ?: return false
        val isSynced = mutex.withLock {
            if (active.value != account) return false
            try {
                _progress.value = SyncProgress(done = 0, total = 0)
                renewAccess(backend)
                val cipher = crypto.syncCipher(vaultKey)
                pull(backend, cipher)
                push(backend, cipher, account)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                _progress.value = null
            }
        }
        finishApplying()
        return isSynced
    }

    private fun finishApplying() {
        if (finishing?.isActive == true) return
        finishing = scope.launch { collections.forEach { it.finish() } }
    }

    override fun answerSwitch(answer: SwitchAnswer) {
        switchAnswer.complete(answer)
    }

    override suspend fun removeFromDevice() = mutex.withLock {
        active.value = null
        collections.forEach { collection ->
            collection.heldKeys().filter { collection.group(it) in PERSONAL_GROUPS }.forEach { collection.apply(it, null) }
        }
        edits.discardAll()
        store.putString(ACCOUNT_KEY, "")
    }

    private suspend fun prepare(backend: SyncBackend, account: Account) {
        if (store.getString(ACCOUNT_KEY) == account.userId) return
        store.putString(ACCESS_KEY, "")
        pushed.clear()
        if (needsSwitchAnswer(account)) {
            while (askAboutSwitch() == SwitchAnswer.AccountOnly) {
                if (keepOnlyAccountItems(backend)) {
                    store.putString(ACCOUNT_KEY, account.userId)
                    return
                }
            }
        }
        store.putString(ACCOUNT_KEY, account.userId)
        catchUp { true }
    }

    private fun needsSwitchAnswer(account: Account): Boolean =
        !account.isNew && !store.getString(ACCOUNT_KEY).isNullOrEmpty() && personalItems().isNotEmpty()

    private suspend fun askAboutSwitch(): SwitchAnswer {
        switchAnswer = CompletableDeferred()
        _asksAboutSwitch.value = true
        return try {
            switchAnswer.await()
        } finally {
            _asksAboutSwitch.value = false
        }
    }

    private suspend fun keepOnlyAccountItems(backend: SyncBackend): Boolean = try {
        val cipher = crypto.syncCipher(checkNotNull(accounts.vaultKey()))
        val before = personalItems()
        edits.discardAll()
        store.putString(CURSOR_KEY, "")
        val inAccount = mutex.withLock {
            renewAccess(backend)
            val rows = backend.pull(null)
            rows.forEach { apply(it, cipher) }
            rows.filterNot { it.deleted }.mapNotNull { row -> open(row, cipher)?.let { SyncItemKey(row.collection, it.key) } }.toSet()
        }
        collections.forEach { it.finish() }
        mutex.withLock { (before - inAccount).forEach { enabled(it)?.apply(it.key, null) } }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private fun personalItems(): Set<SyncItemKey> = collections
        .flatMap { collection -> collection.heldKeys().map { SyncItemKey(collection.name, it) } }
        .filterTo(mutableSetOf()) { enabled(it)?.group(it.key) in PERSONAL_GROUPS }

    private suspend fun rejoinTurnedOnGroups() {
        var previous = choices.enabled.value
        choices.enabled.collect { enabled ->
            val turnedOn = enabled - previous
            previous = enabled
            if (turnedOn.isEmpty() || active.value == null) return@collect
            catchUp { it in turnedOn }
            sync()
        }
    }

    private fun catchUp(includes: (SyncGroup?) -> Boolean) {
        store.putString(CURSOR_KEY, "")
        edits.include(collections.flatMap { collection -> collection.localKeys().filter { includes(collection.group(it)) }.map { SyncItemKey(collection.name, it) } })
    }

    private fun enabled(item: SyncItemKey): SyncCollection? =
        collections.firstOrNull { it.name == item.collection }?.takeIf { it.group(item.key) in choices.enabled.value }

    private suspend fun renewAccess(backend: SyncBackend) {
        val paidUntil = store.getString(ACCESS_KEY)?.toLongOrNull() ?: 0
        if (now() >= paidUntil) store.putString(ACCESS_KEY, backend.renewAccess().toString())
    }

    private suspend fun pull(backend: SyncBackend, cipher: SyncCipher) {
        val rows = backend.pull(store.getString(CURSOR_KEY)?.ifEmpty { null })
        _progress.value = SyncProgress(done = 0, total = rows.size + edits.edits.value.size)
        rows.forEach {
            apply(it, cipher)
            advance(1)
        }
        rows.lastOrNull()?.let { store.putString(CURSOR_KEY, it.updatedAt) }
    }

    private suspend fun apply(row: SyncRow, cipher: SyncCipher) {
        if (pushed[row.itemKey] == row.payload) return
        val payload = open(row, cipher) ?: return
        val key = SyncItemKey(row.collection, payload.key)
        val collection = enabled(key) ?: return
        val editedAt = edits.edits.value[key]
        if (editedAt != null && editedAt > Instant.parse(row.updatedAt).toEpochMilliseconds()) return
        collection.apply(payload.key, payload.value.takeUnless { row.deleted })
        editedAt?.let { edits.settled(key, it) }
    }

    private fun open(row: SyncRow, cipher: SyncCipher): Payload? =
        runCatching { json.decodeFromString(Payload.serializer(), cipher.open(row.payload)) }.getOrNull()

    private suspend fun push(backend: SyncBackend, cipher: SyncCipher, account: Account) {
        val pending = edits.edits.value
        if (pending.isEmpty()) return
        val uploads = pending.keys.mapNotNull { upload(it, cipher) }
        if (uploads.isNotEmpty()) backend.push(account.userId, uploads)
        uploads.forEach { pushed[it.itemKey] = it.payload }
        pending.forEach { (key, editedAt) -> edits.settled(key, editedAt) }
        advance(pending.size)
    }

    private fun advance(steps: Int) {
        _progress.update { current -> current?.let { it.copy(done = minOf(it.done + steps, it.total)) } }
    }

    private fun upload(key: SyncItemKey, cipher: SyncCipher): SyncUpload? {
        val collection = enabled(key) ?: return null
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
        const val CURSOR_KEY = "sync_row_cursor" // Not "sync_cursor", so devices that lost a server once read every row again.
        const val PUSH_DELAY_MS = 1_000L
        const val PULL_DELAY_MS = 300L
        const val START_WAIT_MS = 15_000L
        const val CONNECT_WAIT_MS = 30_000L
        val PERSONAL_GROUPS = setOf(SyncGroup.Servers, SyncGroup.Trakt)
        val json = Json { ignoreUnknownKeys = true }
    }
}
