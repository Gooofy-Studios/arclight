package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val ImdbYellow = Color(0xFFF5C518)
private val TomatoRed = Color(0xFFFA320A)
private val LeafGreen = Color(0xFF008C33)
private val SplatGreen = Color(0xFF0AC855)
private val MarkSize = 18.dp
private val SplatRadii = listOf(1f, 0.62f, 0.9f, 0.55f, 1f, 0.6f, 0.85f, 0.58f, 0.95f, 0.6f)

@Composable
fun ImdbMark() {
    Text(
        "IMDb",
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color.Black),
        modifier = Modifier.background(ImdbYellow, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
fun TomatoMark(isFresh: Boolean) {
    Canvas(Modifier.size(MarkSize)) {
        if (isFresh) {
            val top = 3.dp.toPx()
            val diameter = min(size.width, size.height - top)
            drawCircle(TomatoRed, radius = diameter / 2, center = Offset(size.width / 2, top + diameter / 2))
            val leaf = Size(10.dp.toPx(), 4.dp.toPx())
            drawOval(LeafGreen, topLeft = Offset((size.width - leaf.width) / 2, 0f), size = leaf)
        } else {
            drawPath(splat(size), SplatGreen)
        }
    }
}

private fun splat(size: Size): Path {
    val radius = min(size.width, size.height) / 2
    return Path().apply {
        SplatRadii.forEachIndexed { index, scale ->
            val angle = index.toDouble() / SplatRadii.size * 2 * PI - PI / 2
            val x = size.width / 2 + (cos(angle) * radius * scale).toFloat()
            val y = size.height / 2 + (sin(angle) * radius * scale).toFloat()
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}
