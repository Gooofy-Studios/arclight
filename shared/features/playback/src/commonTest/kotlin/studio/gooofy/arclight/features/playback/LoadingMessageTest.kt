package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.presentation.LoadingMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LoadingMessageTest {
    @Test
    fun staysQuietForShortLoads() {
        assertNull(LoadingMessage.text(elapsedSeconds = 1.0, isConverted = true, hasStarted = false))
    }

    @Test
    fun explainsEachStepOfStartingPlayback() {
        assertEquals("Connecting to your server", LoadingMessage.text(3.0, isConverted = false, hasStarted = false))
        assertEquals("Loading the video", LoadingMessage.text(8.0, isConverted = false, hasStarted = false))
        assertEquals("Your server is converting the video", LoadingMessage.text(8.0, isConverted = true, hasStarted = false))
        assertEquals("This is taking longer than usual. Your server may be busy.", LoadingMessage.text(20.0, isConverted = true, hasStarted = false))
    }

    @Test
    fun saysBufferingOncePlaybackHasStarted() {
        assertEquals("Buffering", LoadingMessage.text(3.0, isConverted = true, hasStarted = true))
        assertEquals("Still buffering. Your connection may be slow.", LoadingMessage.text(20.0, isConverted = false, hasStarted = true))
    }
}
