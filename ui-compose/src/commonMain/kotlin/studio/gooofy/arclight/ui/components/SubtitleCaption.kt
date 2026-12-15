package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.SubtitleColumn
import studio.gooofy.arclight.core.model.SubtitleCue
import studio.gooofy.arclight.core.model.SubtitleSpan
import studio.gooofy.arclight.features.playback.domain.SubtitleBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle

private const val BOX_ALPHA = 0.5f
private const val OUTLINE_WIDTH = 5f
private val SoftShadow = Shadow(Color.Black, blurRadius = 4f)

@Composable
fun SubtitleCaption(cue: SubtitleCue, style: SubtitleStyle, modifier: Modifier = Modifier) {
    val base = MaterialTheme.typography.titleLarge
    val textStyle = base.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = base.fontSize * cue.sizeScale * style.size.scale,
        color = Color(0xFF000000 or style.color.rgb.toLong()),
        textAlign = cue.placement.column.textAlign,
    )
    val text = cue.annotated()
    when (style.background) {
        SubtitleBackground.None -> Text(text, style = textStyle.copy(shadow = SoftShadow), modifier = modifier)
        SubtitleBackground.Outline -> OutlinedText(text, textStyle, modifier)
        SubtitleBackground.Box -> Text(
            text,
            style = textStyle.copy(shadow = SoftShadow),
            modifier = modifier
                .background(Color.Black.copy(alpha = BOX_ALPHA), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun OutlinedText(text: AnnotatedString, style: TextStyle, modifier: Modifier) {
    Box(modifier) {
        Text(AnnotatedString(text.text), style = style.copy(color = Color.Black, drawStyle = Stroke(OUTLINE_WIDTH)))
        Text(text, style = style)
    }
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

private val SubtitleColumn.textAlign: TextAlign
    get() = when (this) {
        SubtitleColumn.Left -> TextAlign.Start
        SubtitleColumn.Center -> TextAlign.Center
        SubtitleColumn.Right -> TextAlign.End
    }
