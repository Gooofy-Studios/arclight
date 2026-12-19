package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.features.playback.domain.SubtitlePosition
import kotlin.test.Test
import kotlin.test.assertEquals

class SubtitlePositionTest {
    @Test
    fun captionsSitJustAboveTheScopeLineOnATablet() {
        assertEquals(218.2, SubtitlePosition.Default.bottomInset(1366.0, 1024.0, safeBottom = 20.0), 0.1)
    }

    @Test
    fun aPositiveStepLiftsCaptionsByThatShareOfTheScreen() {
        val base = SubtitlePosition.Default.bottomInset(1366.0, 1024.0, safeBottom = 0.0)

        assertEquals(base + 102.4, SubtitlePosition(10).bottomInset(1366.0, 1024.0, safeBottom = 0.0), 0.01)
    }

    @Test
    fun captionsNeverDropBelowTheRestingInsetOnAWidePhone() {
        assertEquals(24.0, SubtitlePosition(-15).bottomInset(874.0, 402.0, safeBottom = 21.0))
    }
}
