package studio.gooofy.arclight.features.trakt.data

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import studio.gooofy.arclight.core.storage.AccountSync
import studio.gooofy.arclight.features.trakt.domain.TraktApi
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.TraktTokens
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class TraktClient(
    private val api: TraktApi,
    private val accounts: TraktAccounts,
    private val accountSync: AccountSync,
    private val now: () -> Instant = Clock.System::now,
) {
    private val renewal = Mutex()

    suspend fun <T> call(profileId: String, request: suspend TraktApi.(accessToken: String) -> T): T {
        val tokens = tokens(profileId)
        val usable = if (tokens.isExpired) renewed(profileId, tokens) else tokens
        return try {
            api.request(usable.access)
        } catch (e: TraktException) {
            if (e.error != TraktError.SignedOut) throw e
            api.request(renewed(profileId, usable).access)
        }
    }

    private suspend fun renewed(profileId: String, stale: TraktTokens): TraktTokens = renewal.withLock {
        withContext(NonCancellable) {
            newerTokens(profileId, stale) ?: syncedTokens(profileId, stale) ?: refreshed(profileId, stale)
        }
    }

    private suspend fun refreshed(profileId: String, stale: TraktTokens): TraktTokens = try {
        api.refresh(stale.refresh).also {
            accounts.renew(profileId, it)
            accountSync.sync()
        }
    } catch (e: TraktException) {
        if (e.error != TraktError.InvalidGrant) throw e
        syncedTokens(profileId, stale) ?: run {
            accounts.refuse(stale)
            throw TraktException(TraktError.SignedOut, e)
        }
    }

    private suspend fun syncedTokens(profileId: String, stale: TraktTokens): TraktTokens? {
        accountSync.sync()
        return newerTokens(profileId, stale)
    }

    private fun newerTokens(profileId: String, stale: TraktTokens): TraktTokens? =
        tokens(profileId).takeIf { it.refresh != stale.refresh && !it.isExpired }

    private fun tokens(profileId: String): TraktTokens = accounts.connection(profileId)?.tokens ?: throw TraktException(TraktError.SignedOut)

    private val TraktTokens.isExpired: Boolean get() = expiresAt - now() < EXPIRY_MARGIN

    private companion object {
        val EXPIRY_MARGIN = 1.hours
    }
}
