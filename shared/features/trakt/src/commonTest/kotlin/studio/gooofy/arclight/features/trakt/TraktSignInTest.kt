package studio.gooofy.arclight.features.trakt

import io.ktor.http.Url
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.testing.InMemorySecureStore
import studio.gooofy.arclight.features.trakt.data.DefaultTraktSignIn
import studio.gooofy.arclight.features.trakt.data.TraktApp
import studio.gooofy.arclight.features.trakt.domain.SignInState
import studio.gooofy.arclight.features.trakt.domain.TraktError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

class TraktSignInTest {
    private val trakt = TraktHarness()

    private fun TestScope.signIn() = with(trakt) {
        DefaultTraktSignIn(TraktApp("client", "Arclight/1"), api, accounts, states, InMemorySecureStore(), backgroundScope, { "challenge" }) { clock }
    }

    private fun returnUrl(signInUrl: String, state: String? = Url(signInUrl).parameters["state"]) = "${TraktApp.REDIRECT_URI}?code=abc&state=$state"

    @Test
    fun theSignInPageGetsAPkceRequest() = runTest {
        val parameters = Url(signIn().begin()).parameters

        assertEquals("client", parameters["client_id"])
        assertEquals("https://gooofystudios.com/arclight/trakt", parameters["redirect_uri"])
        assertEquals("challenge", parameters["code_challenge"])
        assertEquals("S256", parameters["code_challenge_method"])
        assertNull(parameters["client_secret"])
    }

    @Test
    fun returningConnectsTheProfileThatStarted() = runTest {
        val signIn = signIn()
        val url = signIn.begin()

        signIn.finish(returnUrl(url))
        runCurrent()

        assertEquals("sam", trakt.accounts.connection("main")?.username)
        assertEquals(false, signIn.state.value.isWorking)
    }

    @Test
    fun aCodeApprovedOnAnotherDeviceConnectsTheProfile() = runTest {
        val signIn = signIn()
        signIn.beginWithCode()
        runCurrent()
        assertEquals("ABCD1234", signIn.state.value.code?.code)
        trakt.api.failure = TraktError.Offline
        advanceTimeBy(6.seconds)
        assertNull(trakt.accounts.connection("main"))

        trakt.api.failure = null
        trakt.api.isCodeApproved = true
        advanceTimeBy(6.seconds)

        assertEquals("sam", trakt.accounts.connection("main")?.username)
        assertNull(signIn.state.value.code)
    }

    @Test
    fun aCodeNobodyUsesRunsOutAndCancellingStopsWaiting() = runTest {
        val signIn = signIn()
        signIn.beginWithCode()
        advanceTimeBy(601.seconds)
        assertEquals(TraktError.InvalidGrant, signIn.state.value.error)

        signIn.beginWithCode()
        runCurrent()
        signIn.cancel()
        trakt.api.isCodeApproved = true
        advanceTimeBy(60.seconds)

        assertNull(trakt.accounts.connection("main"))
        assertEquals(SignInState(), signIn.state.value)
    }

    @Test
    fun aReturnThatDoesNotMatchIsRefused() = runTest {
        val signIn = signIn()
        signIn.begin()

        signIn.finish(returnUrl("https://auth.trakt.tv", state = "forged"))
        runCurrent()

        assertNull(trakt.accounts.connection("main"))
        assertNotNull(signIn.state.value.error)
    }

    @Test
    fun aReturnNobodyAskedForIsIgnored() = runTest {
        val signIn = signIn()

        signIn.finish(returnUrl("https://auth.trakt.tv", state = "forged"))
        runCurrent()

        assertNull(trakt.accounts.connection("main"))
        assertNull(signIn.state.value.error)
    }

    @Test
    fun signingInAgainKeepsTheConnectionAndWhatWasMerged() = runTest {
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        val signIn = signIn()

        signIn.finish(returnUrl(signIn.begin()))
        runCurrent()

        assertEquals("connection", trakt.connection.id)
        assertEquals(setOf("server"), trakt.accounts.mergedSources("main"))
    }

    @Test
    fun disconnectingRevokesTheSignInAndForgetsEverything() = runTest {
        trakt.connect()
        trakt.accounts.markMerged("main", "server")
        val signIn = signIn()

        signIn.disconnect()
        assertEquals("access", trakt.api.revoked)
        assertNull(trakt.accounts.connection("main"))
        signIn.finish(returnUrl(signIn.begin()))
        runCurrent()

        assertNotEquals("connection", trakt.connection.id)
        assertEquals(emptySet(), trakt.accounts.mergedSources("main"))
    }
}
