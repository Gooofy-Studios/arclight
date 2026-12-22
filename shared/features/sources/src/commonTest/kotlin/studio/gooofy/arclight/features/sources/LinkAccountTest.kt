package studio.gooofy.arclight.features.sources

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.LinkedServer
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.sources.data.DefaultServerRepository
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerEffect
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class LinkAccountTest {
    private val den = LinkedServer("den-id", "Den", owner = null)
    private val shared = LinkedServer("shared-id", "Shared", owner = "Sam")
    private val sources = TestSources()
    private val viewModel by lazy {
        AddServerViewModel(DefaultServerRepository(sources.connectors, sources.sessionStore, discovery = { emptyList() }, linking = sources.linking))
    }
    private val link get() = viewModel.state.value.link

    @Test
    fun anAccountWithOneServerConnectsByItself() = runViewModelTest {
        sources.linking.servers = listOf(den)
        viewModel.onAction(AddServerAction.ChooseKind(SourceKind.Plex))
        runCurrent()
        assertEquals("COD1", link?.code)

        sources.linking.token = "account"
        advanceTimeBy(3.seconds)

        assertEquals(AddServerEffect.ServerAdded, viewModel.effects.first())
        val request = sources.plex.authRequests.single()
        assertEquals("account" to "den-id", request.accountToken to request.serverId)
        assertEquals(1, sources.sessionStore.sessions.value.size)
    }

    @Test
    fun severalServersAreOfferedToPickFrom() = runViewModelTest {
        sources.linking.servers = listOf(den, shared)
        sources.linking.token = "account"
        viewModel.onAction(AddServerAction.ChooseKind(SourceKind.Plex))
        advanceTimeBy(3.seconds)
        assertEquals(listOf(den, shared), link?.servers)
        assertTrue(sources.plex.authRequests.isEmpty())

        viewModel.onAction(AddServerAction.ChooseLinkedServer(shared))

        assertEquals(AddServerEffect.ServerAdded, viewModel.effects.first())
        assertEquals("shared-id", sources.plex.authRequests.single().serverId)
    }

    @Test
    fun losingTheConnectionKeepsWaitingAndAnExpiredCodeIsReplaced() = runViewModelTest {
        sources.linking.pollFailures += listOf(AppError.Unreachable, AppError.Server(404))
        viewModel.onAction(AddServerAction.ChooseKind(SourceKind.Plex))

        advanceTimeBy(3.seconds)
        assertEquals("COD1", link?.code)
        advanceTimeBy(2.seconds)
        assertEquals("COD2", link?.code)
        assertNull(link?.error)
        viewModel.onAction(AddServerAction.BackToSources)
    }

    @Test
    fun anAccountWithoutServersSaysSo() = runViewModelTest {
        sources.linking.token = "account"
        viewModel.onAction(AddServerAction.ChooseKind(SourceKind.Plex))
        advanceTimeBy(3.seconds)

        assertEquals(AppError.NoServers, link?.error)
    }

    @Test
    fun goingBackStopsWaiting() = runViewModelTest {
        viewModel.onAction(AddServerAction.ChooseKind(SourceKind.Plex))
        runCurrent()

        viewModel.onAction(AddServerAction.BackToSources)
        sources.linking.servers = listOf(den)
        sources.linking.token = "account"
        advanceTimeBy(10.seconds)

        assertNull(viewModel.state.value.kind)
        assertNull(link)
        assertTrue(sources.sessionStore.sessions.value.isEmpty())
    }
}
