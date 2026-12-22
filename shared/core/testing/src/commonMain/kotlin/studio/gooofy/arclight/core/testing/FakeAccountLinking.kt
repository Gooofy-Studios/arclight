package studio.gooofy.arclight.core.testing

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.AccountLinking
import studio.gooofy.arclight.core.model.LinkCode
import studio.gooofy.arclight.core.model.LinkedServer

class FakeAccountLinking : AccountLinking {
    override val linkUrl = "https://link.test"

    var token: String? = null
    var servers = emptyList<LinkedServer>()
    val pollFailures = ArrayDeque<AppError>()
    var codesRequested = 0
        private set

    override suspend fun requestCode(deviceId: String) = LinkCode((++codesRequested).toLong(), "COD$codesRequested")

    override suspend fun token(code: LinkCode, deviceId: String): String? {
        pollFailures.removeFirstOrNull()?.let { throw AppException(it) }
        return token
    }

    override suspend fun servers(accountToken: String, deviceId: String): List<LinkedServer> = servers
}
