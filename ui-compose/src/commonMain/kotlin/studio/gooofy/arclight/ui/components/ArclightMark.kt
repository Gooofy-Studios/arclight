package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val VIEW_LEFT = 14f
private const val VIEW_TOP = 12f
private const val VIEW_WIDTH = 92f
private const val VIEW_HEIGHT = 96f
private const val STRIPE_PITCH = 9f
private const val STRIPE_HEIGHT = 5.5f
private val boltOutline = listOf(74f to 14f, 34f to 66f, 56f to 66f, 44f to 106f, 88f to 50f, 64f to 50f)

@Composable
fun ArclightMark(modifier: Modifier = Modifier, height: Dp = 26.dp) {
    val colors = ArclightTheme.colors
    val brush = Brush.verticalGradient(listOf(colors.accentBright, colors.accent))
    Canvas(modifier.size(height * (VIEW_WIDTH / VIEW_HEIGHT), height)) {
        val scale = size.height / VIEW_HEIGHT
        fun point(x: Float, y: Float) = Offset((x - VIEW_LEFT) * scale, (y - VIEW_TOP) * scale)
        val bolt = Path().apply {
            boltOutline.forEachIndexed { index, (x, y) -> if (index == 0) moveTo(point(x, y).x, point(x, y).y) else lineTo(point(x, y).x, point(x, y).y) }
            close()
        }
        clipPath(bolt) {
            var top = 14f
            while (top < VIEW_TOP + VIEW_HEIGHT) {
                drawRect(brush, topLeft = point(VIEW_LEFT, top), size = Size(size.width, STRIPE_HEIGHT * scale))
                top += STRIPE_PITCH
            }
        }
    }
}

@Composable
fun Wordmark(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        ArclightMark()
        Text("arclight", style = ArclightTheme.typography.wordmark)
    }
}

@Composable
fun AppTile(size: Dp) {
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(size * APP_TILE_RADIUS)
    Box(
        Modifier
            .size(size)
            .shadow(14.dp, shape, spotColor = colors.shadow)
            .background(Brush.verticalGradient(listOf(colors.tileTop, colors.tileBottom)), shape),
        contentAlignment = Alignment.Center,
    ) {
        ArclightMark(height = size * APP_TILE_MARK)
    }
}

private const val APP_TILE_RADIUS = 0.24f
private const val APP_TILE_MARK = 0.52f
