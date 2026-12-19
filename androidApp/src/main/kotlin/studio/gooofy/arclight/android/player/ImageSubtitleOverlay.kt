package studio.gooofy.arclight.android.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.text.Cue
import studio.gooofy.arclight.features.playback.domain.SubtitlePosition

@Composable
fun ImageSubtitleOverlay(engine: PlaybackEngine, position: SubtitlePosition) {
    val aspect = engine.videoAspect?.toFloat() ?: return
    val cues = engine.imageCues
    val images = remember(cues) { cues.mapNotNull { cue -> cue.bitmap?.let { cue to it.asImageBitmap() } } }
    if (images.isEmpty()) return
    Canvas(Modifier.fillMaxSize()) {
        val video = fittedRect(size, aspect)
        images.forEach { (cue, image) ->
            val bounds = cue.bounds(video, image).lifted(video, position)
            drawImage(
                image,
                dstOffset = IntOffset(bounds.left.toInt(), bounds.top.toInt()),
                dstSize = IntSize(bounds.width.toInt(), bounds.height.toInt()),
            )
        }
    }
}

private fun fittedRect(container: Size, aspect: Float): Rect {
    val width = minOf(container.width, container.height * aspect)
    val height = width / aspect
    return Rect((container.width - width) / 2, (container.height - height) / 2, (container.width + width) / 2, (container.height + height) / 2)
}

private fun Cue.bounds(video: Rect, image: ImageBitmap): Rect {
    val width = video.width * size.orWhenUnset(image.width / video.width)
    val height = if (bitmapHeight == Cue.DIMEN_UNSET) width * image.height / image.width else video.height * bitmapHeight
    val left = video.left + video.width * position.orWhenUnset(0.5f) - width * anchorShare(positionAnchor)
    val top = video.top + video.height * line.orWhenUnset(1f) - height * anchorShare(lineAnchor)
    return Rect(left, top, left + width, top + height)
}

private fun Rect.lifted(video: Rect, position: SubtitlePosition): Rect =
    if (center.y > video.center.y) translate(0f, -video.height * position.imageLift) else this

private fun Float.orWhenUnset(fallback: Float): Float = if (this == Cue.DIMEN_UNSET) fallback else this

private fun anchorShare(anchor: Int): Float = when (anchor) {
    Cue.ANCHOR_TYPE_MIDDLE -> 0.5f
    Cue.ANCHOR_TYPE_END -> 1f
    else -> 0f
}
