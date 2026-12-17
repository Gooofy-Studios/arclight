package studio.gooofy.arclight.features.cast

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.cast.data.CastReceiverHost
import studio.gooofy.arclight.features.cast.data.CastRequest
import studio.gooofy.arclight.features.cast.domain.AdvertisedDevice
import studio.gooofy.arclight.features.cast.data.CastAccounts
import studio.gooofy.arclight.features.cast.data.CastSignIn
import studio.gooofy.arclight.features.cast.domain.CastAccount
import studio.gooofy.arclight.features.cast.domain.CastInvitation
import studio.gooofy.arclight.features.cast.domain.CastMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CastReceiverHostTest {
    private val sources = TestSources(testSession(id = "home").copy(serverId = "emby-server", username = "Ahmed"))
    private val transport = FakeTransport()
    private val network = FakeNearbyNetwork()

    @Test
    fun startingAdvertisesThisDeviceOnTheListeningPort() = hostTest { host ->
        host.start()
        advanceUntilIdle()

        assertEquals(listOf(AdvertisedDevice(sources.sessionStore.deviceId, "Living room iPad", FakeTransport.PORT)), network.advertised)
    }

    @Test
    fun stoppingWithdrawsTheAdvertisement() = hostTest { host ->
        host.start()
        advanceUntilIdle()

        host.stop()
        advanceUntilIdle()

        assertTrue(network.advertised.isEmpty())
    }

    @Test
    fun playForAServerThisDeviceKnowsOpensThePlayerWhereTheSenderWas() = hostTest { host ->
        val requests = mutableListOf<CastRequest>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { host.requests.toList(requests) }
        val sender = started(host)

        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()

        val selection = TrackSelection(VersionId("v1"), audioStreamIndex = 1, subtitleStreamIndex = 3)
        assertEquals(listOf(CastRequest("home", "movie", PlaybackStart(selection, positionSeconds = 754.0, isCast = true))), requests)
    }

    @Test
    fun playForAServerThisDeviceDoesNotKnowIsTurnedDown() = hostTest { host ->
        val sender = started(host)

        sender.send(play(serverId = "someone-elses-server"))
        advanceUntilIdle()

        assertEquals(CastMessage.Unavailable, sender.receive())
    }

    @Test
    fun controlsFromTheCastingSenderReachThePlayer() = hostTest { host ->
        val commands = mutableListOf<CastMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { host.commands.toList(commands) }
        val sender = started(host)
        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()

        sender.send(CastMessage.Seek(120.0))
        sender.send(CastMessage.SelectSubtitle(4))
        advanceUntilIdle()

        assertEquals(listOf(CastMessage.Seek(120.0), CastMessage.SelectSubtitle(4)), commands)
    }

    @Test
    fun controlsFromASenderThatIsNotCastingAreIgnored() = hostTest { host ->
        val sender = started(host)
        val commands = mutableListOf<CastMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { host.commands.toList(commands) }

        sender.send(CastMessage.Pause)
        advanceUntilIdle()

        assertTrue(commands.isEmpty())
    }

    @Test
    fun playerReportsGoBackToTheCastingSender() = hostTest { host ->
        val sender = started(host)
        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()
        val status = CastMessage.Status("movie", positionSeconds = 760.0, durationSeconds = 7_200.0, isPlaying = true, audioStreamIndex = 1, subtitleStreamIndex = 3)

        host.report(status)
        advanceUntilIdle()

        assertEquals(status, sender.receive())
    }

    @Test
    fun aCastWhilePlayingAsksFirst() = hostTest { host ->
        val requests = recordRequests(host)
        openPlayer(host)
        val sender = started(host)

        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()

        assertEquals(CastInvitation(1, "Kitchen iPhone", "VisionQuest: No Strings"), host.invitation.value)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun acceptingAnInvitationOpensTheCast() = hostTest { host ->
        val requests = recordRequests(host)
        openPlayer(host)
        val sender = started(host)
        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()

        host.accept(host.invitation.value!!)
        advanceUntilIdle()

        assertEquals(null, host.invitation.value)
        assertEquals("movie", requests.single().itemId)
    }

    @Test
    fun decliningAnInvitationTellsTheSender() = hostTest { host ->
        val requests = recordRequests(host)
        openPlayer(host)
        val sender = started(host)
        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()

        host.decline(host.invitation.value!!)
        advanceUntilIdle()

        assertEquals(CastMessage.Declined, sender.receive())
        assertEquals(null, host.invitation.value)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun theCastingSenderChangesWhatPlaysWithoutAsking() = hostTest { host ->
        val requests = recordRequests(host)
        val sender = started(host)
        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()
        openPlayer(host)

        sender.send(play(serverId = "emby-server").copy(itemId = "next-episode"))
        advanceUntilIdle()

        assertEquals(null, host.invitation.value)
        assertEquals(listOf("movie", "next-episode"), requests.map { it.itemId })
    }

    @Test
    fun aSenderThatLeavesWithdrawsItsInvitation() = hostTest { host ->
        openPlayer(host)
        val sender = started(host)
        sender.send(play(serverId = "emby-server"))
        advanceUntilIdle()

        sender.close()
        advanceUntilIdle()

        assertEquals(null, host.invitation.value)
    }

    @Test
    fun aCastFromAnotherAccountAsksTheSenderFirst() = hostTest { host ->
        val requests = recordRequests(host)
        val sender = started(host)

        sender.send(play(serverId = "emby-server", userId = "other"))
        advanceUntilIdle()

        assertEquals(CastMessage.AccountDiffers("Ahmed"), sender.receive())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun playingWithoutSavingUsesThisDevicesAccountAndSavesNothing() = hostTest { host ->
        val requests = recordRequests(host)
        val sender = started(host)

        sender.send(play(serverId = "emby-server", userId = "other", account = CastAccount.Unsaved))
        advanceUntilIdle()

        val request = requests.single()
        assertEquals("home", request.sourceId)
        assertFalse(request.start.savesHistory)
    }

    @Test
    fun anotherProfileWithTheSendersAccountPlaysAsThatAccount() = hostTest { host ->
        sources.sessionStore.saveSynced(testSession(id = "home").copy(serverId = "emby-server", userId = "other", profileId = "kids"))
        val requests = recordRequests(host)
        val sender = started(host)

        sender.send(play(serverId = "emby-server", userId = "other"))
        advanceUntilIdle()

        val request = requests.single()
        assertTrue(request.start.savesHistory)
        assertEquals("other", sources.sessionStore.session(SourceId(request.sourceId)).userId)
        assertEquals(listOf("home"), sources.sessionStore.sessions.value.map { it.sourceId.value })
    }

    @Test
    fun signingInOnThisDevicePlaysAsTheSendersAccount() = hostTest { host ->
        val requests = recordRequests(host)
        val sender = signInAsked(host)

        assertEquals(CastSignIn(1, "Kitchen iPhone", "Other", "Server", needsPassword = true), host.signIn.value)
        assertTrue(host.signIn(host.signIn.value!!, "secret"))
        advanceUntilIdle()

        assertEquals(null, host.signIn.value)
        assertEquals("other", sources.sessionStore.session(SourceId(requests.single().sourceId)).userId)
        assertTrue(sender.isOpen)
    }

    @Test
    fun aWrongPasswordKeepsAsking() = hostTest { host ->
        val requests = recordRequests(host)
        signInAsked(host)

        assertFalse(host.signIn(host.signIn.value!!, "wrong"))

        assertEquals("Other", host.signIn.value?.userName)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun cancellingTheSignInTellsTheSender() = hostTest { host ->
        val sender = signInAsked(host)

        host.cancelSignIn(host.signIn.value!!)
        advanceUntilIdle()

        assertEquals(CastMessage.SignInCancelled, sender.receive())
        assertEquals(null, host.signIn.value)
    }

    private suspend fun TestScope.signInAsked(host: CastReceiverHost): MemoryChannel {
        val baseUrl = sources.sessionStore.session(SourceId("home")).baseUrl
        sources.connector.publicUsers[baseUrl] = listOf(ServerUser("other", "Other", hasPassword = true))
        sources.connector.passwords["Other"] = "secret"
        val sender = started(host)
        sender.send(play(serverId = "emby-server", userId = "other", account = CastAccount.SignIn))
        advanceUntilIdle()
        return sender
    }

    private fun TestScope.recordRequests(host: CastReceiverHost): List<CastRequest> {
        val requests = mutableListOf<CastRequest>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { host.requests.toList(requests) }
        return requests
    }

    private fun TestScope.openPlayer(host: CastReceiverHost) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { host.invitation.collect {} }
    }

    private fun TestScope.started(host: CastReceiverHost): MemoryChannel {
        host.start()
        advanceUntilIdle()
        return transport.connectSender()
    }

    private fun hostTest(block: suspend TestScope.(CastReceiverHost) -> Unit) = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val accounts = CastAccounts(sources.sessionStore, sources.connectors)
        val host = CastReceiverHost(transport, network, sources.sessionStore, ClientInfo("Arclight", "1", "Living room iPad", "en"), accounts, dispatcher)
        block(host)
    }

    private fun play(serverId: String, userId: String = "user", account: CastAccount = CastAccount.Match) = CastMessage.Play(
        serverId = serverId,
        itemId = "movie",
        versionId = "v1",
        positionSeconds = 754.0,
        audioStreamIndex = 1,
        subtitleStreamIndex = 3,
        senderName = "Kitchen iPhone",
        title = "VisionQuest: No Strings",
        userId = userId,
        userName = "Other",
        account = account,
    )
}
