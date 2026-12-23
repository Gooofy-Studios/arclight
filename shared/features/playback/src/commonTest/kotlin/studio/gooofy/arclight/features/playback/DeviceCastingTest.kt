package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.clear
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.cast.domain.CastAccount
import studio.gooofy.arclight.features.cast.domain.CastChannel
import studio.gooofy.arclight.features.cast.domain.CastIdentity
import studio.gooofy.arclight.features.cast.domain.CastInvitation
import studio.gooofy.arclight.features.cast.domain.CastMessage
import studio.gooofy.arclight.features.cast.domain.CastRemote
import studio.gooofy.arclight.features.cast.domain.DeviceCasting
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.presentation.CastAccountChoice
import studio.gooofy.arclight.features.playback.presentation.DeviceControl
import studio.gooofy.arclight.features.playback.presentation.DevicePlayback
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerCommand
import studio.gooofy.arclight.features.playback.presentation.PlayerViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceCastingTest {
    private val sources = TestSources(testSession()).apply {
        connector.item = testItem(
            runtimeSeconds = 7_200.0,
            versions = listOf(
                testVersion(
                    streams = listOf(
                        testStream(0, StreamType.Video, "hevc"),
                        testStream(1, StreamType.Audio, "eac3"),
                        testStream(2, StreamType.Audio, "ac3", isDefault = false),
                        testStream(3, StreamType.Subtitle, "srt", isForced = true, isTextSubtitle = true),
                    ),
                ),
            ),
        )
        connector.subtitleText = "1\n00:00:01,000 --> 00:00:02,000\nHello\n"
    }
    private val preferences = DefaultPlaybackPreferences(InMemoryPreferenceStore(), ClientInfo("Arclight", "1", "Test", "en"))
    private val casting = FakeDeviceCasting()
    private val tv = NearbyDevice("tv", "Living room TV", "10.0.0.20", 50_000)

    @Test
    fun castingToAnArclightDeviceSendsWhatIsPlayingThere() = runViewModelTest {
        val viewModel = sender()
        viewModel.onAction(PlayerAction.Progressed(30.0, isPlaying = true))

        viewModel.onAction(PlayerAction.CastToDevice(tv))
        testScheduler.advanceUntilIdle()

        assertEquals(CastMessage.Play("emby-server", "item", "version", 30.0, audioStreamIndex = 1, subtitleStreamIndex = 3, senderName = "Kitchen iPhone", title = "Film item", userId = "user", userName = "Other"), casting.receiver.received.first())
        val ready = viewModel.ready()
        assertEquals("Living room TV", ready.castingTo)
        assertEquals(DevicePlayback(30.0, 7_200.0, isPlaying = true), ready.device)
        assertTrue(ready.allowsSubtitles)
    }

    @Test
    fun subtitlesChosenWhileCastingToADeviceAreShownThere() = runViewModelTest {
        val viewModel = castingSender()

        viewModel.onAction(PlayerAction.SelectSubtitle(null))
        testScheduler.advanceUntilIdle()

        assertEquals(CastMessage.SelectSubtitle(null), casting.receiver.received.last())
        assertEquals(null, viewModel.ready().subtitles.streamIndex)
        assertTrue(sources.connector.transcodeRequests.isEmpty())
    }

    @Test
    fun playbackControlsGoToTheDevice() = runViewModelTest {
        val viewModel = castingSender()

        viewModel.onAction(PlayerAction.ControlDevice(DeviceControl.Pause))
        viewModel.onAction(PlayerAction.ControlDevice(DeviceControl.Seek(600.0)))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(CastMessage.Pause, CastMessage.Seek(600.0)), casting.receiver.received.drop(1))
        assertEquals(DevicePlayback(600.0, 7_200.0, isPlaying = false), viewModel.ready().device)
    }

    @Test
    fun volumeChangesGoToTheDeviceAndOutlastItsLateReports() = runViewModelTest {
        val viewModel = castingSender()
        val status = CastMessage.Status("item", 30.0, 7_200.0, isPlaying = true, volume = 0.4)
        casting.receiver.reply(status)
        testScheduler.advanceUntilIdle()
        assertEquals(0.4, viewModel.ready().device?.volume)

        viewModel.onAction(PlayerAction.ControlDevice(DeviceControl.SetVolume(0.5)))
        casting.receiver.reply(status)
        testScheduler.advanceTimeBy(500)

        assertEquals(CastMessage.SetVolume(0.5), casting.receiver.received.last())
        assertEquals(0.5, viewModel.ready().device?.volume)

        testScheduler.advanceUntilIdle()
        casting.receiver.reply(status.copy(volume = 0.7))
        testScheduler.advanceUntilIdle()
        assertEquals(0.7, viewModel.ready().device?.volume)
    }

    @Test
    fun theSenderSetsTheVolumeHereAndHearsAboutIt() = runViewModelTest {
        val remote = FakeRemote()
        val viewModel = receiver(remote)
        val commands = recordCommands(viewModel)

        remote.commands.emit(CastMessage.SetVolume(1.4))
        viewModel.onAction(PlayerAction.Progressed(310.0, isPlaying = true, volume = 1.0))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf<PlayerCommand>(PlayerCommand.SetVolume(1.0)), commands)
        assertEquals(1.0, (remote.reported.last() as CastMessage.Status).volume)
    }

    @Test
    fun theDeviceReportsWhereItIs() = runViewModelTest {
        val viewModel = castingSender()

        casting.receiver.reply(CastMessage.Status("item", 300.0, 7_200.0, isPlaying = false, audioStreamIndex = 2, subtitleStreamIndex = null))
        testScheduler.advanceUntilIdle()

        val ready = viewModel.ready()
        assertEquals(DevicePlayback(300.0, 7_200.0, isPlaying = false), ready.device)
        assertEquals(2, ready.stream.audioStreamIndex)
        assertEquals(null, ready.subtitles.streamIndex)
    }

    @Test
    fun aDeviceWithoutThisServerHandsPlaybackBack() = runViewModelTest {
        val viewModel = castingSender()

        casting.receiver.reply(CastMessage.Unavailable)
        testScheduler.advanceTimeBy(1_000)

        val ready = viewModel.ready()
        assertEquals(null, ready.castingTo)
        assertEquals("Living room TV isn't signed in to this server", ready.castNotice)
        assertEquals(3, ready.subtitles.streamIndex)

        testScheduler.advanceUntilIdle()
        assertEquals(null, viewModel.ready().castNotice)
    }

    @Test
    fun stoppingOnTheDeviceClosesThePlayer() = runViewModelTest {
        val viewModel = castingSender()
        val commands = mutableListOf<PlayerCommand>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.commands.toList(commands) }

        casting.receiver.reply(CastMessage.Status("item", 30.0, 7_200.0, isPlaying = true))
        casting.receiver.reply(CastMessage.Stopped("item"))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf<PlayerCommand>(PlayerCommand.Close), commands)
    }

    @Test
    fun aDeviceThatDeclinesHandsPlaybackBack() = runViewModelTest {
        val viewModel = castingSender()

        casting.receiver.reply(CastMessage.Declined)
        testScheduler.advanceTimeBy(1_000)

        assertEquals(null, viewModel.ready().castingTo)
        assertEquals("Living room TV declined", viewModel.ready().castNotice)
    }

    @Test
    fun aDeviceThatRefusesTheConnectionHandsPlaybackBack() = runViewModelTest {
        casting.connection = { error("Refused") }

        assertConnectionLost(sender())
    }

    @Test
    fun aDeviceThatNeverAnswersHandsPlaybackBack() = runViewModelTest {
        casting.connection = { withTimeout(100) { awaitCancellation() } }

        assertConnectionLost(sender())
    }

    @Test
    fun aDeviceOnAnotherAccountAsksHowToPlay() = runViewModelTest {
        val viewModel = castingSender()

        casting.receiver.reply(CastMessage.AccountDiffers("Ahmed"))
        testScheduler.advanceUntilIdle()

        assertEquals(CastAccountChoice("Living room TV", signedInAs = "Ahmed", userName = "Other"), viewModel.ready().accountChoice)
    }

    @Test
    fun choosingHowToPlaySendsTheCastAgain() = runViewModelTest {
        val viewModel = castingSender()
        casting.receiver.reply(CastMessage.AccountDiffers("Ahmed"))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.ChooseCastAccount(CastAccount.Unsaved))
        testScheduler.advanceUntilIdle()

        val plays = casting.receiver.received.filterIsInstance<CastMessage.Play>()
        assertEquals(listOf(CastAccount.Match, CastAccount.Unsaved), plays.map { it.account })
        assertEquals(null, viewModel.ready().accountChoice)
    }

    @Test
    fun cancellingTheAccountChoiceKeepsPlayingHere() = runViewModelTest {
        val viewModel = castingSender()
        casting.receiver.reply(CastMessage.AccountDiffers("Ahmed"))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.ChooseCastAccount(null))
        testScheduler.advanceUntilIdle()

        assertEquals(null, viewModel.ready().castingTo)
        assertEquals(null, viewModel.ready().accountChoice)
    }

    @Test
    fun aCancelledSignInHandsPlaybackBack() = runViewModelTest {
        val viewModel = castingSender()

        casting.receiver.reply(CastMessage.SignInCancelled)
        testScheduler.advanceTimeBy(1_000)

        assertEquals(null, viewModel.ready().castingTo)
        assertEquals("Sign-in on Living room TV was cancelled", viewModel.ready().castNotice)
    }

    @Test
    fun aCastThatDoesNotSaveHistoryReportsNothing() = runViewModelTest {
        val viewModel = playerViewModel(sources, preferences, start = PlaybackStart(positionSeconds = 300.0, isCast = true, savesHistory = false))

        viewModel.onAction(PlayerAction.Progressed(7_000.0, isPlaying = true))
        viewModel.clear()
        testScheduler.advanceUntilIdle()

        assertTrue(sources.connector.reports.isEmpty())
        assertTrue(sources.connector.playedChanges.isEmpty())
    }

    @Test
    fun closingThePlayerLeavesTheDevicePlaying() = runViewModelTest {
        val viewModel = castingSender()

        viewModel.clear()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf<CastMessage>(), casting.receiver.received.drop(1))
    }

    @Test
    fun aCastFromAnotherDevicePausesAndAsks() = runViewModelTest {
        val remote = FakeRemote()
        val viewModel = playerViewModel(sources, preferences, remote = remote)
        val commands = recordCommands(viewModel)
        viewModel.onAction(PlayerAction.Progressed(40.0, isPlaying = true))

        remote.invitation.value = invitation
        testScheduler.advanceUntilIdle()

        assertEquals(invitation, viewModel.ready().castInvitation)
        assertEquals(listOf<PlayerCommand>(PlayerCommand.Pause), commands)
    }

    @Test
    fun acceptingACastHandsTheScreenOver() = runViewModelTest {
        val remote = FakeRemote()
        val viewModel = playerViewModel(sources, preferences, remote = remote)
        val commands = recordCommands(viewModel)
        viewModel.onAction(PlayerAction.Progressed(40.0, isPlaying = true))
        remote.invitation.value = invitation
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.AnswerCast(accepts = true))
        remote.invitation.value = null
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(invitation), remote.accepted)
        assertEquals(listOf<PlayerCommand>(PlayerCommand.Pause), commands)
    }

    @Test
    fun decliningACastResumesPlayback() = runViewModelTest {
        val remote = FakeRemote()
        val viewModel = playerViewModel(sources, preferences, remote = remote)
        val commands = recordCommands(viewModel)
        viewModel.onAction(PlayerAction.Progressed(40.0, isPlaying = true))
        remote.invitation.value = invitation
        testScheduler.advanceUntilIdle()

        viewModel.onAction(PlayerAction.AnswerCast(accepts = false))
        remote.invitation.value = null
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(invitation), remote.declined)
        assertEquals(null, viewModel.ready().castInvitation)
        assertEquals(listOf(PlayerCommand.Pause, PlayerCommand.Play), commands)
    }

    @Test
    fun aCastStartsWhereTheSenderWasWithItsTracks() = runViewModelTest {
        val viewModel = receiver(FakeRemote())

        val ready = viewModel.ready()
        assertEquals(300.0, ready.stream.startSeconds)
        assertEquals(2, ready.stream.audioStreamIndex)
        assertEquals(null, ready.subtitles.streamIndex)
        assertFalse(ready.canCast)
    }

    @Test
    fun theSenderControlsTheCast() = runViewModelTest {
        val remote = FakeRemote()
        val viewModel = receiver(remote)
        val commands = mutableListOf<PlayerCommand>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.commands.toList(commands) }

        remote.commands.emit(CastMessage.Seek(120.0))
        remote.commands.emit(CastMessage.Pause)
        remote.commands.emit(CastMessage.SelectSubtitle(3))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(PlayerCommand.Seek(120.0), PlayerCommand.Pause), commands)
        assertEquals("Hello", viewModel.ready().subtitles.textAt(1.5))
    }

    @Test
    fun theCastReportsItsProgressAndEndToTheSender() = runViewModelTest {
        val remote = FakeRemote()
        val viewModel = receiver(remote)

        viewModel.onAction(PlayerAction.Progressed(310.0, isPlaying = true))
        viewModel.clear()

        assertEquals(
            listOf(CastMessage.Status("item", 310.0, 7_200.0, isPlaying = true, audioStreamIndex = 2, subtitleStreamIndex = null), CastMessage.Stopped("item")),
            remote.reported,
        )
    }

    private val invitation = CastInvitation(1, "Kitchen iPad", "VisionQuest: No Strings")

    private fun TestScope.assertConnectionLost(viewModel: PlayerViewModel) {
        viewModel.onAction(PlayerAction.CastToDevice(tv))
        testScheduler.advanceTimeBy(1_000)

        assertEquals(null, viewModel.ready().castingTo)
        assertEquals("Lost connection to Living room TV", viewModel.ready().castNotice)
    }

    private fun TestScope.recordCommands(viewModel: PlayerViewModel): List<PlayerCommand> {
        val commands = mutableListOf<PlayerCommand>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.commands.toList(commands) }
        return commands
    }

    private fun TestScope.sender() = playerViewModel(sources, preferences, casting = casting)

    private fun TestScope.castingSender() = sender().also {
        it.onAction(PlayerAction.CastToDevice(tv))
        testScheduler.advanceUntilIdle()
    }

    private fun TestScope.receiver(remote: FakeRemote) = playerViewModel(
        sources,
        preferences,
        start = PlaybackStart(TrackSelection(VersionId("version"), audioStreamIndex = 2, subtitleStreamIndex = null), positionSeconds = 300.0, isCast = true),
        remote = remote,
    )
}

private class FakeDeviceCasting : DeviceCasting {
    val receiver = FakeReceiverEnd()
    var connection: suspend () -> CastChannel = { receiver.senderEnd }

    override val deviceName = "Kitchen iPhone"

    override fun identity(sourceId: SourceId) = CastIdentity("emby-server", "user", "Other")

    override suspend fun connect(device: NearbyDevice): CastChannel = connection()
}

private class FakeReceiverEnd {
    private val toReceiver = Channel<CastMessage>(Channel.UNLIMITED)
    private val toSender = Channel<CastMessage>(Channel.UNLIMITED)
    val received = mutableListOf<CastMessage>()

    val senderEnd = object : CastChannel {
        override val messages: Flow<CastMessage> = toSender.receiveAsFlow()

        override suspend fun send(message: CastMessage) {
            received += message
            toReceiver.trySend(message)
        }

        override fun close() = Unit
    }

    fun reply(message: CastMessage) {
        toSender.trySend(message)
    }
}

private class FakeRemote : CastRemote {
    override val commands = MutableSharedFlow<CastMessage>()
    override val invitation = MutableStateFlow<CastInvitation?>(null)
    val reported = mutableListOf<CastMessage>()
    val accepted = mutableListOf<CastInvitation>()
    val declined = mutableListOf<CastInvitation>()

    override fun report(message: CastMessage) {
        reported += message
    }

    override fun accept(invitation: CastInvitation) {
        accepted += invitation
    }

    override fun decline(invitation: CastInvitation) {
        declined += invitation
    }
}
