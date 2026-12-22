package studio.gooofy.arclight.features.sources.presentation

import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.LinkCode
import studio.gooofy.arclight.core.model.LinkedServer
import studio.gooofy.arclight.features.sources.domain.LinkedAccount
import studio.gooofy.arclight.features.sources.domain.ServerRepository
import kotlin.time.Duration.Companion.seconds

data class LinkState(
    val url: String,
    val code: String? = null,
    val servers: List<LinkedServer> = emptyList(),
    val isAdding: Boolean = false,
    val error: AppError? = null,
)

internal class AccountLinkFlow(private val repository: ServerRepository, private val update: ((LinkState) -> LinkState) -> Unit) {
    private var account: LinkedAccount? = null

    suspend fun link(): Boolean = reportingErrors {
        update { LinkState(repository.linkUrl) }
        val linked = awaitAccount()
        account = linked
        when (linked.servers.size) {
            0 -> throw AppException(AppError.NoServers)
            1 -> add(linked, linked.servers.single())
            else -> false.also { update { it.copy(servers = linked.servers) } }
        }
    }

    suspend fun add(server: LinkedServer): Boolean = reportingErrors { account?.let { add(it, server) } ?: false }

    private suspend fun awaitAccount(): LinkedAccount {
        while (true) {
            val code = repository.requestLinkCode()
            update { it.copy(code = code.code) }
            pollUntilExpired(code)?.let { return it }
        }
    }

    private suspend fun pollUntilExpired(code: LinkCode): LinkedAccount? {
        while (true) {
            delay(POLL_INTERVAL)
            try {
                repository.linkedAccount(code)?.let { return it }
            } catch (e: AppException) {
                when (e.error) {
                    AppError.Unreachable -> Unit
                    AppError.Server(CODE_EXPIRED) -> return null
                    else -> throw e
                }
            }
        }
    }

    private suspend fun add(account: LinkedAccount, server: LinkedServer): Boolean {
        update { it.copy(isAdding = true, error = null) }
        repository.addLinkedServer(account, server)
        return true
    }

    private suspend fun reportingErrors(step: suspend () -> Boolean): Boolean = try {
        step()
    } catch (e: AppException) {
        update { it.copy(isAdding = false, error = e.error) }
        false
    }

    private companion object {
        val POLL_INTERVAL = 2.seconds
        const val CODE_EXPIRED = 404
    }
}
