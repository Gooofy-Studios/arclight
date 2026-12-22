package studio.gooofy.arclight.features.playback

import studio.gooofy.arclight.core.model.SubtitleColumn
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitleFormat
import studio.gooofy.arclight.core.model.SubtitlePlacement
import studio.gooofy.arclight.core.model.SubtitleRow
import studio.gooofy.arclight.core.model.SubtitleSpan
import studio.gooofy.arclight.features.playback.domain.subtitles.SubtitleParser
import kotlin.test.Test
import kotlin.test.assertEquals

class SubtitleParserTest {
    @Test
    fun srtKeepsStylingAndTopPosition() {
        val srt = "﻿1\r\n00:00:01,500 --> 00:00:04,000\r\n{\\an8}<i>Hello</i> <font color=\"#ff0000\">there</font>\r\n\r\n" +
            "2\n01:02:03.250 --> 01:02:05.000\nSecond line\n\n3\n00:00:09,000 --> 00:00:10,000\n<b></b>\n"

        assertEquals(
            listOf(
                SubtitleCue(
                    1.5, 4.0,
                    listOf(SubtitleSpan("Hello", isItalic = true), SubtitleSpan(" "), SubtitleSpan("there", rgb = 0xFF0000)),
                    SubtitlePlacement(SubtitleRow.Top),
                ),
                SubtitleCue(3723.25, 3725.0, listOf(SubtitleSpan("Second line"))),
            ),
            SubtitleParser.parse(srt, SubtitleFormat.Srt),
        )
    }

    @Test
    fun webVttReadsShortTimesSettingsAndClasses() {
        val vtt = "WEBVTT\n\nNOTE skipped\n\nintro\n00:01.000 --> 00:02.500 line:0 align:left\n<v Anna><c.yellow>Look</c> <b>up</b>\n\n" +
            "00:00:03.000 --> 00:00:04.000 line:50%\nMiddle\n"

        assertEquals(
            listOf(
                SubtitleCue(
                    1.0, 2.5,
                    listOf(SubtitleSpan("Look", rgb = 0xFFFF00), SubtitleSpan(" "), SubtitleSpan("up", isBold = true)),
                    SubtitlePlacement(SubtitleRow.Top, SubtitleColumn.Left),
                ),
                SubtitleCue(3.0, 4.0, listOf(SubtitleSpan("Middle")), SubtitlePlacement(SubtitleRow.Middle)),
            ),
            SubtitleParser.parse(vtt, SubtitleFormat.WebVtt),
        )
    }

    @Test
    fun assAppliesStylesOverridesAndPositions() {
        val cues = SubtitleParser.parse(ASS, SubtitleFormat.Ass)

        assertEquals(
            listOf(
                SubtitleCue(1.0, 3.5, listOf(SubtitleSpan("Hello,\n", isItalic = true), SubtitleSpan("world", isItalic = true, rgb = 0x0000FF)), sizeScale = 1f),
                SubtitleCue(2.0, 4.0, listOf(SubtitleSpan("SIGN", isBold = true)), SubtitlePlacement(SubtitleRow.Top, SubtitleColumn.Right), sizeScale = 1.5f),
                SubtitleCue(5.0, 6.0, listOf(SubtitleSpan("Up top")), SubtitlePlacement(SubtitleRow.Top), sizeScale = 1f),
            ),
            cues,
        )
    }

    @Test
    fun legacySsaAlignmentMapsToRows() {
        val ssa = "[V4 Styles]\nFormat: Name, Fontsize, Alignment\nStyle: Default,20,6\n\n" +
            "[Events]\nFormat: Marked, Start, End, Style, Text\nDialogue: Marked=0,0:00:01.00,0:00:02.00,Default,Top center\n"

        assertEquals(SubtitlePlacement(SubtitleRow.Top), SubtitleParser.parse(ssa, SubtitleFormat.Ass).single().placement)
    }

    private companion object {
        val ASS = """
            [Script Info]
            PlayResX: 384
            PlayResY: 288

            [V4+ Styles]
            Format: Name, Fontname, Fontsize, PrimaryColour, Bold, Italic, Underline, Alignment
            Style: Default,Arial,20,&H00FFFFFF,0,-1,0,2
            Style: Sign,Arial,30,&H00FFFFFF,-1,0,0,5

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Comment: 0,0:00:00.00,0:00:09.00,Default,,0,0,0,,Ignored
            Dialogue: 0,0:00:01.00,0:00:03.50,Default,,0,0,0,,Hello,\N{\c&HFF0000&}world
            Dialogue: 0,0:00:02.00,0:00:04.00,Sign,,0,0,0,,{\pos(300,40)\blur2\bord3}SIGN
            Dialogue: 0,0:00:02.00,0:00:04.00,Sign,,0,0,0,,{\p1}m 0 0 l 10 10{\p0}
            Dialogue: 0,0:00:05.00,0:00:06.00,*Default,,0,0,0,,{\an8\i0}Up top
        """.trimIndent()
    }

    @Test
    fun webVttPiecesAreReadWhateverTheirFormatSays() {
        val pieces = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nOne\n\nWEBVTT\n\nWEBVTT\n\n00:10:03.000 --> 00:10:04.000\nTwo\n"

        assertEquals(
            listOf(SubtitleCue(1.0, 2.0, listOf(SubtitleSpan("One"))), SubtitleCue(603.0, 604.0, listOf(SubtitleSpan("Two")))),
            SubtitleParser.parse(pieces, SubtitleFormat.Srt),
        )
    }
}
