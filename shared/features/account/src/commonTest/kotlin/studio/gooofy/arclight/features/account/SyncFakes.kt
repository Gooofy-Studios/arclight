package studio.gooofy.arclight.features.account

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.Exported
import studio.gooofy.arclight.features.account.domain.SwitchAnswer
import studio.gooofy.arclight.features.account.domain.SyncBackend
import studio.gooofy.arclight.features.account.domain.SyncCipher
import studio.gooofy.arclight.features.account.domain.SyncCollection
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.features.account.domain.SyncProgress
import studio.gooofy.arclight.features.account.domain.SyncRow
import studio.gooofy.arclight.features.account.domain.SyncUpload
import kotlin.time.Instant

class FakeSyncCipher(private val vaultKey: String) : SyncCipher {
    override fun seal(plain: String): String = "$vaultKey|$plain"

    override fun open(sealed: String): String = sealed.removePrefix("$vaultKey|").also { check(it != sealed) }

    override fun itemKey(collection: String, key: String): String = "$vaultKey|$collection:$key"
}

class FakeSyncBackend(private val clock: () -> Long) : SyncBackend {
    var paidUntil: Long? = Long.MAX_VALUE
    var renewals = 0
    val changes = MutableSharedFlow<Unit>()
    val rows = linkedMapOf<Pair<String, String>, SyncRow>()

    override suspend fun renewAccess(): Long {
        renewals++
        return paidUntil ?: throw AccountException(AccountError.NeedsPro)
    }

    override fun changes(accountId: String): Flow<Unit> = changes

    override suspend fun pull(since: String?): List<SyncRow> =
        rows.values.filter { since == null || Instant.parse(it.updatedAt) > Instant.parse(since) }.sortedBy { Instant.parse(it.updatedAt) }

    override suspend fun push(accountId: String, uploads: List<SyncUpload>) {
        uploads.forEach { put(it.collection, it.itemKey, it.payload, it.deleted) }
    }

    fun put(collection: String, itemKey: String, payload: String, deleted: Boolean = false) {
        rows.remove(collection to itemKey)
        rows[collection to itemKey] = SyncRow(collection, itemKey, payload, deleted, Instant.fromEpochMilliseconds(clock()).toString())
    }
}

class FakeCollection(override val name: String = "settings", private val group: SyncGroup = SyncGroup.Playback) : SyncCollection {
    val values = mutableMapOf<String, String>()
    val localOnly = mutableSetOf<String>()
    val applied = mutableListOf<String>()

    override fun group(key: String): SyncGroup = group

    override fun localKeys(): List<String> = values.keys.toList()

    override fun export(key: String): Exported = when {
        key in localOnly -> Exported.LocalOnly
        else -> values[key]?.let(Exported::Present) ?: Exported.Absent
    }

    override suspend fun apply(key: String, value: String?) {
        applied += key
        if (value == null) values.remove(key) else values[key] = value
    }
}

open class FakeSyncEngine : SyncEngine {
    override val progress: StateFlow<SyncProgress?> = MutableStateFlow(null)
    override val asksAboutSwitch: StateFlow<Boolean> = MutableStateFlow(false)
    override fun answerSwitch(answer: SwitchAnswer) = Unit
    override suspend fun fetchServers(): Boolean = false
    override suspend fun removeFromDevice() = Unit
    override fun start() = Unit
    override fun resume() = Unit
    override fun pause() = Unit
    override suspend fun sync() = Unit
}

object IdleSyncEngine : FakeSyncEngine()
