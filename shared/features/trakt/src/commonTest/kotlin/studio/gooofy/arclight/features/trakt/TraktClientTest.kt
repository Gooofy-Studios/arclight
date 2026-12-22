package studio.gooofy.arclight.features.trakt

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.storage.AccountSync
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.TraktTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class TraktClientTest {
    private val trakt = TraktHarness().apply { connect() }

    private suspend fun username() = trakt.client.call("main") { username(it) }

    @Test
    fun anExpiredSignInIsRenewedAndKept() = runTest {
        trakt.clock = EXPIRES_AT

        assertEquals("sam", username())

        assertEquals(listOf("refresh"), trakt.api.refreshes)
        assertEquals("refresh+", trakt.connection.tokens.refresh)
    }

    @Test
    fun tokensAnotherDeviceRenewedAreUsedInsteadOfRefreshing() = runTest {
        trakt.clock = EXPIRES_AT
        trakt.api.validAccess = "synced"
        trakt.accountSync = AccountSync { trakt.accounts.renew("main", TraktTokens("synced", "synced-refresh", EXPIRES_AT + 7.days)) }

        assertEquals("sam", username())

        assertEquals(emptyList(), trakt.api.refreshes)
    }

    @Test
    fun losingARefreshRacePicksUpTheWinnersTokens() = runTest {
        trakt.clock = EXPIRES_AT
        trakt.api.validAccess = "synced"
        trakt.api.validRefresh = "synced-refresh"
        var syncs = 0
        trakt.accountSync = AccountSync { if (++syncs == 2) trakt.accounts.renew("main", TraktTokens("synced", "synced-refresh", EXPIRES_AT + 7.days)) }

        assertEquals("sam", username())

        assertFalse(trakt.accounts.current!!.needsReconnect)
    }

    @Test
    fun aRefusedSignInAsksToReconnectUntilNewTokensArrive() = runTest {
        trakt.clock = EXPIRES_AT
        trakt.api.validRefresh = "other"

        assertEquals(TraktError.SignedOut, assertFailsWith<TraktException> { username() }.error)
        assertTrue(trakt.accounts.current!!.needsReconnect)

        trakt.accounts.renew("main", TraktTokens("access", "other", EXPIRES_AT + 7.days))
        assertFalse(trakt.accounts.current!!.needsReconnect)
        assertEquals("sam", username())
    }

    @Test
    fun goingOfflineWhileRenewingKeepsTheSignIn() = runTest {
        trakt.clock = EXPIRES_AT
        trakt.api.failure = TraktError.Offline

        assertEquals(TraktError.Offline, assertFailsWith<TraktException> { username() }.error)

        assertFalse(trakt.accounts.current!!.needsReconnect)
    }
}
