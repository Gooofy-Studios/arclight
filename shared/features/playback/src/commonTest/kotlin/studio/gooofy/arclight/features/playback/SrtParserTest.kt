package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.features.playback.domain.SrtParser
import kotlin.test.Test
import kotlin.test.assertEquals

class SrtParserTest {
    @Test
    fun parsesCuesAndStripsMarkup() {
        val srt = "1\r\n00:00:01,500 --> 00:00:04,000\r\n<i>Hello</i>\r\n{\\an8}there\r\n\r\n" +
            "2\n01:02:03.250 --> 01:02:05.000\nSecond line\n\n3\n00:00:09,000 --> 00:00:10,000\n<b></b>\n"

        assertEquals(
            listOf(
                SubtitleCue(1.5, 4.0, "Hello\nthere"),
                SubtitleCue(3723.25, 3725.0, "Second line"),
            ),
            SrtParser.parse(srt),
        )
    }
}
