package studio.gooofy.arclight.features.sources

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.sources.data.DefaultServerRepository
import studio.gooofy.arclight.features.sources.presentation.ServerAddress
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsAction
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerSettingsViewModelTest {
    private val baseUrl = "http://192.168.1.20:8096"
    private val ahmed = ServerUser("1", "Ahmed", hasPassword = true)
    private val other = ServerUser("2", "Other", hasPassword = false)
    private val server = testSession(id = "$baseUrl:1", baseUrl = baseUrl).copy(userId = "1", username = "Ahmed", serverId = "server-id")
    private val sources = TestSources(server)
    private val viewModel by lazy {
        ServerSettingsViewModel(server.sourceId.value, DefaultServerRepository(sources.connectors, sources.sessionStore, discovery = { emptyList() }, linking = sources.linking))
    }

    @Test
    fun showsWhoIsSignedInAndTheAddresses() = runViewModelTest {
        assertEquals("Ahmed", viewModel.state.value.username)
        assertEquals(listOf(ServerAddress(baseUrl, isHome = true, isCurrent = true)), viewModel.state.value.addresses)
    }

    @Test
    fun anOlderSignInWithoutAUsernameLooksItUp() = runViewModelTest {
        val older = TestSources(server.copy(username = null))
        older.connector.publicUsers[baseUrl] = listOf(ahmed, other)
        val viewModel = ServerSettingsViewModel(server.sourceId.value, DefaultServerRepository(older.connectors, older.sessionStore, discovery = { emptyList() }, linking = older.linking))

        testScheduler.advanceUntilIdle()

        assertEquals("Ahmed", viewModel.state.value.username)
    }

    @Test
    fun theUserListMarksWhoIsSignedIn() = runViewModelTest {
        sources.connector.publicUsers[baseUrl] = listOf(ahmed, other)

        viewModel.onAction(ServerSettingsAction.OpenUsers)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(ahmed, other), viewModel.state.value.userStep?.users)
        assertEquals(ahmed, viewModel.state.value.userStep?.marked)
        assertNull(viewModel.state.value.userStep?.chosen)
    }

    @Test
    fun choosingTheSignedInUserJustCloses() = runViewModelTest {
        sources.connector.publicUsers[baseUrl] = listOf(ahmed, other)
        viewModel.onAction(ServerSettingsAction.OpenUsers)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(ServerSettingsAction.ChooseUser(ahmed))

        assertNull(viewModel.state.value.userStep)
        assertEquals(emptyList(), sources.connector.authRequests)
    }

    @Test
    fun switchingToAUserWithoutAPasswordReplacesTheSignIn() = runViewModelTest {
        sources.connector.publicUsers[baseUrl] = listOf(ahmed, other)
        viewModel.onAction(ServerSettingsAction.OpenUsers)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(ServerSettingsAction.ChooseUser(other))
        testScheduler.advanceUntilIdle()

        assertEquals("Other", viewModel.state.value.username)
        assertNull(viewModel.state.value.userStep)
        assertEquals(listOf("Other"), sources.sessionStore.sessions.value.map { it.username })
        assertEquals("$baseUrl:2", viewModel.state.value.sourceId)
    }

    @Test
    fun aWrongPasswordKeepsTheCurrentSignIn() = runViewModelTest {
        val sarah = ServerUser("3", "Sarah", hasPassword = true)
        sources.connector.publicUsers[baseUrl] = listOf(ahmed, sarah)
        sources.connector.passwords["Sarah"] = "secret"
        viewModel.onAction(ServerSettingsAction.OpenUsers)
        testScheduler.advanceUntilIdle()

        viewModel.onAction(ServerSettingsAction.ChooseUser(sarah))
        viewModel.onAction(ServerSettingsAction.PasswordChanged("wrong"))
        viewModel.onAction(ServerSettingsAction.SignIn)
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.Unauthorized, viewModel.state.value.userStep?.error)
        assertEquals(listOf(server.sourceId), sources.sessionStore.sessions.value.map { it.sourceId })
    }

    @Test
    fun addingAnAddressTheServerAnswersOnSavesIt() = runViewModelTest {
        sources.connector.probes["https://henna.example.net/emby"] = ServerProbe("server-id", emptyList())
        viewModel.onAction(ServerSettingsAction.OpenAddAddress)
        viewModel.onAction(ServerSettingsAction.AddressHostChanged("henna.example.net"))
        viewModel.onAction(ServerSettingsAction.AddressPathChanged("emby"))

        viewModel.onAction(ServerSettingsAction.SaveAddress)
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.state.value.addressStep)
        assertEquals(
            ServerAddress("https://henna.example.net/emby", isHome = false, isCurrent = false),
            viewModel.state.value.addresses.last(),
        )
        assertEquals(listOf("https://henna.example.net/emby"), sources.sessionStore.sessions.value.single().addresses)
    }

    @Test
    fun removingTheCurrentAddressMovesToTheNextOne() = runViewModelTest {
        val away = "https://henna.example.net"
        sources.sessionStore.saveSynced(server.copy(addresses = listOf(baseUrl, away)))
        assertTrue(viewModel.state.value.canRemoveAddresses)

        viewModel.onAction(ServerSettingsAction.RemoveAddress(baseUrl))

        assertEquals(listOf(ServerAddress(away, isHome = false, isCurrent = true)), viewModel.state.value.addresses)
        val saved = sources.sessionStore.sessions.value.single()
        assertEquals(away, saved.baseUrl)
        assertEquals(listOf(baseUrl), saved.removedAddresses)
    }

    @Test
    fun theOnlyAddressCannotBeRemoved() = runViewModelTest {
        assertFalse(viewModel.state.value.canRemoveAddresses)

        viewModel.onAction(ServerSettingsAction.RemoveAddress(baseUrl))

        assertEquals(baseUrl, sources.sessionStore.sessions.value.single().baseUrl)
    }

    @Test
    fun addingARemovedAddressBringsItBack() = runViewModelTest {
        val away = "https://henna.example.net"
        sources.sessionStore.saveSynced(server.copy(addresses = listOf(baseUrl), removedAddresses = listOf(away)))
        sources.connector.probes[away] = ServerProbe("server-id", emptyList())
        viewModel.onAction(ServerSettingsAction.OpenAddAddress)
        viewModel.onAction(ServerSettingsAction.AddressHostChanged("henna.example.net"))

        viewModel.onAction(ServerSettingsAction.SaveAddress)
        testScheduler.advanceUntilIdle()

        val saved = sources.sessionStore.sessions.value.single()
        assertEquals(listOf(baseUrl, away), saved.addresses)
        assertEquals(emptyList(), saved.removedAddresses)
    }

    @Test
    fun anAddressOfAnotherServerIsRefused() = runViewModelTest {
        sources.connector.probes["http://other.example.net"] = ServerProbe("other-id", emptyList())
        viewModel.onAction(ServerSettingsAction.OpenAddAddress)
        viewModel.onAction(ServerSettingsAction.AddressHostChanged("http://other.example.net"))

        viewModel.onAction(ServerSettingsAction.SaveAddress)
        testScheduler.advanceUntilIdle()

        assertEquals(AppError.Unreachable, viewModel.state.value.addressStep?.error)
        assertEquals(emptyList(), sources.sessionStore.sessions.value.single().addresses)
    }
}
