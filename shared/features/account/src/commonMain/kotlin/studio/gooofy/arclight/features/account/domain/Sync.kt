package studio.gooofy.arclight.features.account.domain

import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.storage.AccountSync

interface SyncEngine : AccountSync {
    val progress: StateFlow<SyncProgress?>
    fun start()
    fun resume()
}

data class SyncProgress(val done: Int, val total: Int) {
    val fraction: Float get() = if (total == 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}

interface SyncCipher {
    fun seal(plain: String): String
    fun open(sealed: String): String
    fun itemKey(collection: String, key: String): String
}

data class SyncRow(val collection: String, val itemKey: String, val payload: String, val deleted: Boolean, val updatedAt: String)

data class SyncUpload(val collection: String, val itemKey: String, val payload: String, val deleted: Boolean)

interface SyncBackend {
    /** Asks the server to check the purchase again. Returns when the next check is due, in epoch milliseconds. */
    suspend fun renewAccess(): Long
    suspend fun pull(since: String?): List<SyncRow>
    suspend fun push(accountId: String, uploads: List<SyncUpload>)
}

sealed interface Exported {
    data class Present(val value: String) : Exported
    data object Absent : Exported
    data object LocalOnly : Exported
}

enum class SyncGroup { Servers, Settings }

interface SyncChoices {
    val enabled: StateFlow<Set<SyncGroup>>
    fun set(group: SyncGroup, enabled: Boolean)
}

interface SyncCollection {
    val name: String
    val group: SyncGroup
    fun localKeys(): List<String>
    fun export(key: String): Exported
    suspend fun apply(key: String, value: String?)
    suspend fun retry() {}
}
