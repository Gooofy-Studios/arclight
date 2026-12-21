package studio.gooofy.arclight.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val STATUS_BAR_SHARE = 0.7f

fun Modifier.fadesTopEdge(clearUntil: Dp = 0.dp, opaqueFrom: Dp, strength: () -> Float = { 1f }): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        val hidden = Color.Black.copy(alpha = 1f - strength())
        val fade = Brush.verticalGradient(listOf(hidden, Color.Black), startY = clearUntil.toPx(), endY = opaqueFrom.toPx())
        drawRect(fade, size = size.copy(height = opaqueFrom.toPx()), blendMode = BlendMode.DstIn)
    }

fun Modifier.fadesUnderStatusBar(contentTop: Dp, strength: () -> Float = { 1f }): Modifier =
    fadesTopEdge(contentTop * STATUS_BAR_SHARE, contentTop, strength)
