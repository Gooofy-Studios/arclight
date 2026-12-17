package studio.gooofy.arclight.features.playback

import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.StreamDetails
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.appleCapabilities
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.core.testing.testStream
import studio.gooofy.arclight.core.testing.testVersion
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackPreferences
import studio.gooofy.arclight.features.playback.data.DefaultPlaybackRepository
import studio.gooofy.arclight.features.playback.domain.DolbyVisionChoice
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.presentation.InfoRow
import studio.gooofy.arclight.features.playback.presentation.MediaInfo
import studio.gooofy.arclight.features.playback.presentation.MediaInfoAction
import studio.gooofy.arclight.features.playback.presentation.MediaInfoState
import studio.gooofy.arclight.features.playback.presentation.MediaInfoViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class MediaInfoViewModelTest {
    private val session = testSession()
    private val preferences = DefaultPlaybackPreferences(InMemoryPreferenceStore(), ClientInfo("Arclight", "1", "Test", "en"))
    private val sources = TestSources(session).apply {
        connector.item = testItem(
            versions = listOf(
                testVersion(
                    bitrate = 45_230_000,
                    streams = listOf(
                        testStream(0, StreamType.Video, "hevc", DvProfile(7, 6, 6)),
                        testStream(1, StreamType.Audio, "truehd"),
                        testStream(2, StreamType.Audio, "eac3"),
                    ),
                ),
            ),
        )
    }

    @Test
    fun explainsHowTheTitlePlays() = runViewModelTest {
        val info = mediaInfoViewModel().info()

        assertEquals("Plays directly in Dolby Vision, converted on this device", info.headline)
        assertEquals(listOf("Dolby Vision profile 7 is converted to profile 8.1 while it plays."), info.reasons)
        assertEquals(InfoRow("Bitrate", "45.2 Mbit/s"), info.file.rows.last())
        assertEquals(InfoRow("On this device", "Can't play"), info.tabs.first { it.title == "Audio" }.tracks.first().rows.last())
        assertEquals(DolbyVisionChoice.Default, info.dolbyVisionChoice)
    }

    @Test
    fun videoDetailsAreReadable() = runViewModelTest {
        val details = StreamDetails(level = 153.0, frameRate = 23.976023976, colorPrimaries = "bt2020", colorTransfer = "smpte2084")
        sources.connector.item = testItem(
            versions = listOf(testVersion(streams = listOf(testStream(0, StreamType.Video, "hevc").copy(details = details)))),
        )

        val rows = mediaInfoViewModel().info().tabs.single { it.title == "Video" }.tracks.single().rows
        assertEquals("5.1", rows.value("Level"))
        assertEquals("23.976 fps", rows.value("Frame rate"))
        assertEquals("BT.2020, PQ", rows.value("Colour"))
    }

    @Test
    fun choosingHdr10ChangesThePlanAndIsKept() = runViewModelTest {
        mediaInfoViewModel().onAction(MediaInfoAction.SelectDolbyVision(DolbyVisionChoice.Hdr10))

        val info = mediaInfoViewModel().info()
        assertEquals("Plays directly in HDR10", info.headline)
        assertEquals(DolbyVisionChoice.Hdr10, info.dolbyVisionChoice)
    }

    @Test
    fun titlesThatAreNotConvertedHaveNoChoice() = runViewModelTest {
        sources.connector.item = testItem()

        assertEquals(null, mediaInfoViewModel().info().dolbyVisionChoice)
    }

    private fun TestScope.mediaInfoViewModel(): MediaInfoViewModel = MediaInfoViewModel(
        session.sourceId,
        ItemId("item"),
        versionId = null,
        appleCapabilities,
        DefaultPlaybackRepository(sources.access, sources.serverNetwork),
        PlaybackPlanner(),
        preferences,
    ).also { testScheduler.advanceUntilIdle() }

    private fun List<InfoRow>.value(label: String): String? = single { it.label == label }.value

    private fun MediaInfoViewModel.info(): MediaInfo = assertIs<MediaInfoState.Ready>(state.value).info
}
