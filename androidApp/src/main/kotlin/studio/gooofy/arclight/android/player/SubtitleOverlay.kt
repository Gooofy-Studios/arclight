package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.SubtitleColumn
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitleRow
import studio.gooofy.arclight.core.model.SubtitleSpan
import studio.gooofy.arclight.features.playback.presentation.SubtitleState
import kotlin.time.Duration.Companion.milliseconds

private val REFRESH_INTERVAL = 100.milliseconds
private const val BACKGROUND_ALPHA = 0.5f

@Composable
fun SubtitleOverlay(subtitles: SubtitleState, engine: PlaybackEngine, topInset: Dp, bottomInset: Dp) {
    var cues by remember { mutableStateOf(emptyList<SubtitleCue>()) }
    LaunchedEffect(subtitles, engine) {
        while (true) {
            cues = subtitles.cuesAt(engine.playbackTime)
            delay(REFRESH_INTERVAL)
        }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(start = 16.dp, end = 16.dp, top = topInset, bottom = bottomInset)) {
        CaptionStack(cues, SubtitleRow.Top, Alignment.TopCenter)
        CaptionStack(cues, SubtitleRow.Middle, Alignment.Center)
        CaptionStack(cues, SubtitleRow.Bottom, Alignment.BottomCenter)
    }
}

@Composable
private fun CaptionStack(cues: List<SubtitleCue>, row: SubtitleRow, alignment: Alignment) {
    Box(Modifier.fillMaxSize(), contentAlignment = alignment) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            cues.filter { it.placement.row == row }.forEach { cue ->
                Caption(cue, Modifier.fillMaxWidth().wrapContentWidth(cue.placement.column.alignment))
            }
        }
    }
}

@Composable
private fun Caption(cue: SubtitleCue, modifier: Modifier) {
    val style = MaterialTheme.typography.titleLarge
    Text(
        cue.annotated(),
        style = style.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = style.fontSize * cue.sizeScale,
            shadow = Shadow(Color.Black, blurRadius = 4f),
        ),
        color = Color.White,
        textAlign = cue.placement.column.textAlign,
        modifier = modifier
            .background(Color.Black.copy(alpha = BACKGROUND_ALPHA), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

private fun SubtitleCue.annotated(): AnnotatedString = buildAnnotatedString {
    spans.forEach { span -> withStyle(span.style()) { append(span.text) } }
}

private fun SubtitleSpan.style() = SpanStyle(
    color = rgb?.let { Color(0xFF000000 or it.toLong()) } ?: Color.Unspecified,
    fontStyle = if (isItalic) FontStyle.Italic else null,
    fontWeight = if (isBold) FontWeight.Bold else null,
    textDecoration = if (isUnderline) TextDecoration.Underline else null,
)

private val SubtitleColumn.alignment: Alignment.Horizontal
    get() = when (this) {
        SubtitleColumn.Left -> Alignment.Start
        SubtitleColumn.Center -> Alignment.CenterHorizontally
        SubtitleColumn.Right -> Alignment.End
    }

private val SubtitleColumn.textAlign: TextAlign
    get() = when (this) {
        SubtitleColumn.Left -> TextAlign.Start
        SubtitleColumn.Center -> TextAlign.Center
        SubtitleColumn.Right -> TextAlign.End
    }
