package studio.gooofy.arclight.features.account.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.core.storage.AccountSync

interface SyncEngine : AccountSync {
    val progress: StateFlow<SyncProgress?>

    /** True while syncing waits for [answerSwitch], because this device was last used with a different account. */
    val asksAboutSwitch: StateFlow<Boolean>
    fun answerSwitch(answer: SwitchAnswer)

    /**
     * Brings over the account's servers right after signing in. Returns false if the account has none.
     * Servers that don't answer are left for a later try. Throws [AccountException] if the account can't be read.
     */
    suspend fun fetchServers(): Boolean

    /** Removes servers, profiles and Trakt sign-ins after signing out. The account keeps its copies. */
    suspend fun removeFromDevice()
    fun start()
    fun resume()
    fun pause()
}

enum class SwitchAnswer { AddDevice, AccountOnly }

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

    /** Emits when the account may have new rows: on every change, and each time the connection is made. */
    fun changes(accountId: String): Flow<Unit>
}

sealed interface Exported {
    data class Present(val value: String) : Exported
    data object Absent : Exported
    data object LocalOnly : Exported
}

interface SyncChoices {
    val enabled: StateFlow<Set<SyncGroup>>
    fun set(group: SyncGroup, enabled: Boolean)
}

interface SyncCollection {
    val name: String
    fun group(key: String): SyncGroup?
    fun localKeys(): List<String>

    /** Every item on this device, including the ones [localKeys] leaves out because they can't be uploaded. */
    fun heldKeys(): List<String> = localKeys()
    fun export(key: String): Exported
    suspend fun apply(key: String, value: String?)
    suspend fun finish() {}
}
