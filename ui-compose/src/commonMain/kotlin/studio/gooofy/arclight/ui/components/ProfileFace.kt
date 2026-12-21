package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import studio.gooofy.arclight.ui.theme.ArclightAvatars
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun ProfileFace(initial: String, avatar: Int, modifier: Modifier = Modifier, size: Dp = 52.dp, shape: Shape = CircleShape) {
    val colors = ArclightAvatars.gradients[avatar % ArclightAvatars.gradients.size]
    Box(
        modifier.size(size).background(Brush.linearGradient(colors), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = ArclightTheme.typography.largeTitle.copy(fontSize = (size.value * 0.42f).sp, lineHeight = (size.value * 0.5f).sp), color = Color.White)
    }
}

private val AvatarRingGap = 5.dp
private const val AVATAR_RING_ALPHA = 0.5f
private const val TICK_COUNT = 60
private const val MAJOR_TICK_EVERY = 5
private val Tick = 3.dp
private val MajorTick = 4.5.dp
private const val AVATAR_GAP_ALPHA = 0.53f

@Composable
fun AvatarRing(content: @Composable () -> Unit) {
    val colors = ArclightTheme.colors
    Box(
        Modifier
            .background(colors.bg.copy(alpha = AVATAR_GAP_ALPHA), CircleShape)
            .drawBehind { drawTickRing(colors.accentBright.copy(alpha = AVATAR_RING_ALPHA)) }
            .padding(AvatarRingGap),
    ) { content() }
}

private fun DrawScope.drawTickRing(color: Color) {
    val outer = size.minDimension / 2 - 0.5.dp.toPx()
    repeat(TICK_COUNT) { index ->
        val angle = index * 2 * PI / TICK_COUNT
        val length = (if (index % MAJOR_TICK_EVERY == 0) MajorTick else Tick).toPx()
        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        drawLine(color, center + direction * (outer - length), center + direction * outer, 1.dp.toPx())
    }
}
