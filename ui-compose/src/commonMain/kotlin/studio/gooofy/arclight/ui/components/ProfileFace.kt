package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
private const val AVATAR_RING_ALPHA = 0.33f
private const val AVATAR_GAP_ALPHA = 0.53f

@Composable
fun AvatarRing(content: @Composable () -> Unit) {
    val colors = ArclightTheme.colors
    Box(
        Modifier
            .background(colors.bg.copy(alpha = AVATAR_GAP_ALPHA), CircleShape)
            .border(1.dp, colors.accentBright.copy(alpha = AVATAR_RING_ALPHA), CircleShape)
            .padding(AvatarRingGap),
    ) { content() }
}
