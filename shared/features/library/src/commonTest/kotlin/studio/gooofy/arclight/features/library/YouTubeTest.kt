package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.features.library.presentation.youTubeVideoId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class YouTubeTest {
    @Test
    fun readsTheVideoIdFromCommonLinks() {
        listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "http://www.youtube.com/watch?feature=share&v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ?t=3",
            "https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ",
        ).forEach { assertEquals("dQw4w9WgXcQ", youTubeVideoId(it), it) }
    }

    @Test
    fun otherLinksHaveNoVideoId() {
        assertNull(youTubeVideoId("https://vimeo.com/123456"))
    }
}
