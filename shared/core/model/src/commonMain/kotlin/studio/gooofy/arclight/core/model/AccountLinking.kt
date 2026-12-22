package studio.gooofy.arclight.core.model

data class LinkCode(val id: Long, val code: String)

data class LinkedServer(val serverId: String, val name: String, val owner: String?)

interface AccountLinking {
    val linkUrl: String

    suspend fun requestCode(deviceId: String): LinkCode
    suspend fun token(code: LinkCode, deviceId: String): String?
    suspend fun servers(accountToken: String, deviceId: String): List<LinkedServer>
}
