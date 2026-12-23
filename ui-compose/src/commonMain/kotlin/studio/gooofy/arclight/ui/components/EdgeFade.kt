package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val STATUS_BAR_DARKNESS = 0.8f
private const val STATUS_BAR_HELD_UNTIL = 0.6f

fun Modifier.fadesTopEdge(clearUntil: Dp = 0.dp, opaqueFrom: Dp, strength: () -> Float = { 1f }): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        val hidden = Color.Black.copy(alpha = 1f - strength())
        val fade = Brush.verticalGradient(listOf(hidden, Color.Black), startY = clearUntil.toPx(), endY = opaqueFrom.toPx())
        drawRect(fade, size = size.copy(height = opaqueFrom.toPx()), blendMode = BlendMode.DstIn)
    }

@Composable
fun Modifier.shadesStatusBar(contentTop: Dp, strength: () -> Float = { 1f }): Modifier {
    val bg = ArclightTheme.colors.bg
    val dark = bg.copy(alpha = STATUS_BAR_DARKNESS)
    return drawWithContent {
        drawContent()
        val height = contentTop.toPx()
        val shade = Brush.verticalGradient(0f to dark, STATUS_BAR_HELD_UNTIL to dark, 1f to bg.copy(alpha = 0f), startY = 0f, endY = height)
        drawRect(shade, size = size.copy(height = height), alpha = strength())
    }
}
