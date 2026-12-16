package studio.gooofy.arclight.features.sources

import kotlinx.coroutines.flow.first
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.sources.data.DefaultServerRepository
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerEffect
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AddServerViewModelTest {
    private val home = DiscoveredServer(SourceKind.Emby, "home-id", "Home", "http://192.168.1.10:8096")
    private val added = DiscoveredServer(SourceKind.Emby, "added-id", "Added", "http://192.168.1.11:8096")
    private val sources = TestSources(testSession(id = "added").copy(serverId = "added-id"))
    private val viewModel by lazy {
        AddServerViewModel(DefaultServerRepository(sources.connectors, sources.sessionStore) { listOf(home, added) })
    }

    @Test
    fun serversOnTheNetworkThatArentAddedAreListed() = runViewModelTest {
        assertTrue(viewModel.state.value.isSearching)
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.isSearching)
        assertEquals(listOf(home), viewModel.state.value.discovered)
    }

    @Test
    fun choosingAFoundServerFillsInItsAddress() = runViewModelTest {
        testScheduler.advanceUntilIdle()

        viewModel.onAction(AddServerAction.ChooseDiscovered(home))

        assertEquals("http://192.168.1.10:8096", viewModel.state.value.serverUrl)
    }

    @Test
    fun needsAddressAndUsernameToSubmit() = runViewModelTest {
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.onAction(AddServerAction.ServerUrlChanged("emby.local"))
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.onAction(AddServerAction.UsernameChanged("ahmed"))
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun submittingSavesTheServerAndNavigates() = runViewModelTest {
        fillIn()

        viewModel.onAction(AddServerAction.Submit)
        assertTrue(viewModel.state.value.isSubmitting)
        assertFalse(viewModel.state.value.canSubmit)
        testScheduler.advanceUntilIdle()

        assertEquals(AddServerEffect.ServerAdded, viewModel.effects.first())
        assertFalse(viewModel.state.value.isSubmitting)
        assertEquals(listOf("added", "server"), sources.sessionStore.sessions.value.map { it.sourceId.value })
    }

    @Test
    fun rejectedSignInShowsErrorUntilEdited() = runViewModelTest {
        sources.connector.failure = AppError.Unauthorized
        fillIn()

        viewModel.onAction(AddServerAction.Submit)
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.Unauthorized, viewModel.state.value.error)
        assertFalse(viewModel.state.value.isSubmitting)

        viewModel.onAction(AddServerAction.PasswordChanged("right"))
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun ignoresSubmitWhileIncomplete() = runViewModelTest {
        viewModel.onAction(AddServerAction.Submit)
        testScheduler.advanceUntilIdle()

        assertTrue(sources.connector.authRequests.isEmpty())
    }

    private fun fillIn() {
        viewModel.onAction(AddServerAction.ServerUrlChanged("http://emby.local:8096"))
        viewModel.onAction(AddServerAction.UsernameChanged("ahmed"))
        viewModel.onAction(AddServerAction.PasswordChanged("secret"))
    }
}
