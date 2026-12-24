package studio.gooofy.arclight.features.account

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import studio.gooofy.arclight.core.common.AccountLink
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.testing.InMemorySecureStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.account.data.DefaultAccountRepository
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.presentation.WelcomeAction
import studio.gooofy.arclight.features.account.presentation.WelcomeProblem
import studio.gooofy.arclight.features.account.presentation.WelcomeStep
import studio.gooofy.arclight.features.account.presentation.WelcomeViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WelcomeViewModelTest {
    private val backend = FakeAccountBackend().apply { accounts["1111222233334444@test"] = "user-1" }
    private val accounts = DefaultAccountRepository(backend, FakeAccountCrypto(mutableListOf()), InMemorySecureStore(), AccountLink.None)
    private val sessions = TestSources().sessionStore
    private val pro = object : ProAccess {
        override val isPro = MutableStateFlow(false)
    }
    private var fetch: suspend () -> Boolean = { false }
    private val engine = object : FakeSyncEngine() {
        override suspend fun fetchServers(): Boolean = fetch()
    }

    private fun viewModel() = WelcomeViewModel(accounts, engine, sessions, pro)

    private suspend fun signIn() = accounts.signIn(AccountNumber.parse("1111222233334444")!!)

    @Test
    fun startsWithTheChoicesAndGoesBackToThem() = runViewModelTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(WelcomeStep.Start, viewModel.state.value.step)

        viewModel.onAction(WelcomeAction.EnterNumber)
        assertEquals(WelcomeStep.SignIn, viewModel.state.value.step)

        viewModel.onAction(WelcomeAction.Back)
        assertEquals(WelcomeStep.Start, viewModel.state.value.step)
    }

    @Test
    fun signingInWaitsForTheFirstServer() = runViewModelTest {
        fetch = { awaitCancellation() }
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()
        assertEquals(WelcomeStep.Fetching, viewModel.state.value.step)

        sessions.saveSynced(SourceSession(SourceId("home"), SourceKind.Emby, "Home", "http://home", "user", "token", "device"))
        advanceUntilIdle()

        assertTrue(viewModel.state.value.hasServers)
    }

    @Test
    fun saysWhyNoServerArrived() = runViewModelTest {
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()
        assertEquals(WelcomeProblem.NoServers, viewModel.state.value.problem)

        fetch = { true }
        viewModel.onAction(WelcomeAction.Retry)
        advanceUntilIdle()
        assertEquals(WelcomeProblem.ServersUnreachable, viewModel.state.value.problem)

        fetch = { throw AccountException(AccountError.Network) }
        viewModel.onAction(WelcomeAction.Retry)
        advanceUntilIdle()
        assertEquals(WelcomeProblem.Offline, viewModel.state.value.problem)
    }

    @Test
    fun gettingProTriesAgain() = runViewModelTest {
        fetch = { throw AccountException(AccountError.NeedsPro) }
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()
        assertEquals(WelcomeProblem.NeedsPro, viewModel.state.value.problem)

        fetch = { awaitCancellation() }
        pro.isPro.value = true
        advanceUntilIdle()

        assertEquals(WelcomeStep.Fetching, viewModel.state.value.step)
        assertNull(viewModel.state.value.problem)
    }

    @Test
    fun signingOutGoesBackToTheStart() = runViewModelTest {
        fetch = { awaitCancellation() }
        val viewModel = viewModel()
        signIn()
        advanceUntilIdle()

        accounts.signOut()
        advanceUntilIdle()

        assertEquals(WelcomeStep.Start, viewModel.state.value.step)
    }
}
