package studio.gooofy.arclight.features.sources

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.sources.data.DefaultServerRepository
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerEffect
import studio.gooofy.arclight.features.sources.presentation.AddServerState
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import studio.gooofy.arclight.features.sources.presentation.ServerScheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AddServerViewModelTest {
    private val home = DiscoveredServer(SourceKind.Emby, "home-id", "Home", "http://192.168.1.10:8096")
    private val added = DiscoveredServer(SourceKind.Emby, "added-id", "Added", "http://192.168.1.11:8096")
    private val sources = TestSources(testSession(id = "added").copy(serverId = "added-id"))
    private var onNetwork = listOf(home, added)
    private val viewModel by lazy {
        AddServerViewModel(DefaultServerRepository(sources.connectors, sources.sessionStore, discovery = { onNetwork }, linking = sources.linking))
    }

    @Test
    fun serversOnTheNetworkThatArentAddedAreListed() = runViewModelTest {
        assertTrue(viewModel.state.value.isSearching)
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.isSearching)
        assertEquals(listOf(home), viewModel.state.value.discovered)
    }

    @Test
    fun searchingAgainFindsAServerThatWasOff() = runViewModelTest {
        onNetwork = emptyList()
        viewModel
        testScheduler.advanceUntilIdle()
        assertEquals(emptyList(), viewModel.state.value.discovered)
        onNetwork = listOf(home)

        viewModel.onAction(AddServerAction.SearchAgain)
        assertTrue(viewModel.state.value.isSearching)
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.state.value.isSearching)
        assertEquals(listOf(home), viewModel.state.value.discovered)
    }

    @Test
    fun choosingAFoundServerFillsInItsAddress() = runViewModelTest {
        testScheduler.advanceUntilIdle()

        viewModel.onAction(AddServerAction.ChooseDiscovered(home))

        assertEquals(ServerScheme.Http, viewModel.state.value.address.scheme)
        assertEquals("192.168.1.10:8096", viewModel.state.value.address.host)
    }

    @Test
    fun aFoundServerSkipsPickingItsKind() = runViewModelTest {
        viewModel.onAction(AddServerAction.ChooseDiscovered(home.copy(kind = SourceKind.Jellyfin)))

        assertEquals(SourceKind.Jellyfin, viewModel.state.value.kind)
    }

    @Test
    fun goingBackClearsTheFormButKeepsFoundServers() = runViewModelTest {
        assertTrue(viewModel.state.value.isSearching)
        testScheduler.advanceUntilIdle()
        viewModel.onAction(AddServerAction.ChooseDiscovered(home))
        viewModel.onAction(AddServerAction.UsernameChanged("ahmed"))

        viewModel.onAction(AddServerAction.BackToSources)

        assertEquals(AddServerState(isSearching = false, discovered = listOf(home)), viewModel.state.value)
    }

    @Test
    fun theServerDecidesItsKindNotTheChoice() = runViewModelTest {
        sources.jellyfin.probes["http://media.local"] = ServerProbe("jelly-id", emptyList())
        viewModel.onAction(AddServerAction.ChooseKind(SourceKind.Emby))

        signInTo(host = "http://media.local")

        assertTrue(sources.connector.authRequests.isEmpty())
        assertEquals("http://media.local", sources.jellyfin.authRequests.single().baseUrl)
    }

    @Test
    fun aServerThatDoesntIdentifyItselfUsesTheChosenKind() = runViewModelTest {
        viewModel.onAction(AddServerAction.ChooseKind(SourceKind.Jellyfin))

        signInTo(host = "http://media.local")

        assertEquals("ahmed", sources.jellyfin.authRequests.single().username)
    }

    @Test
    fun aFoundServerBehindAPathKeepsThePathApart() = runViewModelTest {
        viewModel.onAction(AddServerAction.ChooseDiscovered(home.copy(address = "https://192.168.1.222/emby")))

        assertEquals(ServerScheme.Https, viewModel.state.value.address.scheme)
        assertEquals("192.168.1.222", viewModel.state.value.address.host)
        assertEquals("emby", viewModel.state.value.address.path)
    }

    @Test
    fun needsOnlyAnAddressToSubmit() = runViewModelTest {
        assertFalse(viewModel.state.value.canSubmit)

        viewModel.onAction(AddServerAction.HostChanged("emby.local"))
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun autoUsesHttpsWhenTheServerAnswersOnIt() = runViewModelTest {
        sources.connector.probes["https://henna.example.net/emby"] = ServerProbe("id", emptyList())
        signInTo(host = "henna.example.net", path = "/emby/")

        assertEquals("https://henna.example.net/emby", sources.connector.authRequests.single().baseUrl)
    }

    @Test
    fun autoWaitsForASlowHttpsServer() = runViewModelTest {
        sources.connector.probes["https://slow.example.net"] = ServerProbe("id", emptyList())
        sources.connector.probes["http://slow.example.net"] = ServerProbe("id", emptyList())
        sources.connector.probeDelays["https://slow.example.net"] = 5_000

        signInTo(host = "slow.example.net")

        assertEquals("https://slow.example.net", sources.connector.authRequests.single().baseUrl)
    }

    @Test
    fun autoFallsBackToHttp() = runViewModelTest {
        signInTo(host = "192.168.1.20:8096")

        assertEquals("http://192.168.1.20:8096", sources.connector.authRequests.single().baseUrl)
    }

    @Test
    fun aChosenProtocolIsUsedAsIs() = runViewModelTest {
        viewModel.onAction(AddServerAction.SchemeChanged(ServerScheme.Https))
        signInTo(host = "192.168.1.20:8096")

        assertEquals("https://192.168.1.20:8096", sources.connector.authRequests.single().baseUrl)
    }

    @Test
    fun typingTheProtocolSelectsIt() = runViewModelTest {
        viewModel.onAction(AddServerAction.HostChanged("https://henna.example.net"))

        assertEquals(ServerScheme.Https, viewModel.state.value.address.scheme)
        assertEquals("henna.example.net", viewModel.state.value.address.host)
    }

    @Test
    fun withoutAUsernameTheServersUsersAreListed() = runViewModelTest {
        val users = listOf(ServerUser("1", "Ahmed", hasPassword = true), ServerUser("2", "Other", hasPassword = false))
        sources.connector.publicUsers["http://emby.local"] = users
        viewModel.onAction(AddServerAction.HostChanged("http://emby.local"))

        viewModel.onAction(AddServerAction.Submit)
        testScheduler.advanceUntilIdle()

        assertEquals(users, viewModel.state.value.users)
        assertTrue(sources.connector.authRequests.isEmpty())
    }

    @Test
    fun pickingAUserWithoutAPasswordSignsIn() = runViewModelTest {
        val other = ServerUser("2", "Other", hasPassword = false)
        sources.connector.publicUsers["http://emby.local"] = listOf(other)
        viewModel.onAction(AddServerAction.HostChanged("http://emby.local"))
        viewModel.onAction(AddServerAction.Submit)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(AddServerAction.PickUser(other))
        testScheduler.advanceUntilIdle()

        assertEquals("Other", sources.connector.authRequests.single().username)
        assertEquals(AddServerEffect.ServerAdded, viewModel.effects.first())
    }

    @Test
    fun aServerThatHidesItsUsersAsksForAUsername() = runViewModelTest {
        viewModel.onAction(AddServerAction.HostChanged("http://emby.local"))

        viewModel.onAction(AddServerAction.Submit)
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.UsernameRequired, viewModel.state.value.error)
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

    @Test
    fun aServerAlreadyAddedIsRefusedBeforeSigningIn() = runViewModelTest {
        sources.connector.probes["http://192.168.1.11:8096"] = ServerProbe("added-id", emptyList())
        viewModel.onAction(AddServerAction.HostChanged("http://192.168.1.11:8096"))

        viewModel.onAction(AddServerAction.Submit)
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.AlreadyAdded, viewModel.state.value.error)
        assertTrue(sources.connector.authRequests.isEmpty())
    }

    private fun TestScope.signInTo(host: String, path: String = "") {
        viewModel.onAction(AddServerAction.HostChanged(host))
        viewModel.onAction(AddServerAction.PathChanged(path))
        viewModel.onAction(AddServerAction.UsernameChanged("ahmed"))
        viewModel.onAction(AddServerAction.Submit)
        testScheduler.advanceUntilIdle()
    }

    private fun fillIn() {
        viewModel.onAction(AddServerAction.HostChanged("http://emby.local:8096"))
        viewModel.onAction(AddServerAction.UsernameChanged("ahmed"))
        viewModel.onAction(AddServerAction.PasswordChanged("secret"))
    }
}
