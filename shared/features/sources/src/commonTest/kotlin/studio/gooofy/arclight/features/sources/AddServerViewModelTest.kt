package studio.gooofy.arclight.features.sources

import kotlinx.coroutines.flow.first
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.testing.TestSources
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
    private val sources = TestSources()
    private val viewModel = AddServerViewModel(DefaultServerRepository(sources.connectors, sources.sessionStore))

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
        assertEquals(1, sources.sessionStore.sessions.value.size)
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
