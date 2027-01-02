package studio.gooofy.arclight.android.player

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.domain.FrameCrop
import studio.gooofy.arclight.features.playback.domain.Trickplay
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PreviewWidth = 168.dp
private val PreviewGap = 12.dp
internal const val PREVIEW_RATIO = 16 / 9f
private const val PREVIEW_EDGE_ALPHA = 0.7f

@Composable
fun SeekPreview(trickplay: Trickplay, seconds: Double, fraction: Float) {
    Column(
        Modifier.floatingAbove(fraction, PreviewGap).width(PreviewWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxs),
    ) {
        val shape = RoundedCornerShape(ArclightRadius.s)
        PreviewFrame(
            trickplay,
            seconds,
            Modifier
                .fillMaxWidth()
                .aspectRatio(PREVIEW_RATIO)
                .clip(shape)
                .border(1.dp, ArclightTheme.colors.accentBright.copy(alpha = PREVIEW_EDGE_ALPHA), shape),
        )
        Text(playbackTimestamp(seconds), style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
internal fun PreviewFrame(trickplay: Trickplay, seconds: Double, modifier: Modifier) {
    val frame = trickplay.frameAt(seconds)
    val image = remember(trickplay, frame.imageIndex) {
        trickplay.image(frame.imageIndex)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap()
    }
    val painter = remember(image, frame) { image?.let { painter(it, frame.crop) } }
    Box(modifier.background(Color.Black)) {
        painter?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

private fun painter(image: ImageBitmap, crop: FrameCrop?): Painter =
    if (crop == null) BitmapPainter(image) else BitmapPainter(image, IntOffset(crop.x, crop.y), IntSize(crop.width, crop.height))

internal fun Modifier.floatingAbove(fraction: Float, gap: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val center = (constraints.maxWidth * fraction).toInt()
    val x = center.coerceIn(placeable.width / 2, (constraints.maxWidth - placeable.width / 2).coerceAtLeast(placeable.width / 2)) - placeable.width / 2
    layout(constraints.maxWidth, 0) { placeable.place(x, -placeable.height - gap.roundToPx()) }
}
