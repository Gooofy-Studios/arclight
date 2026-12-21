package studio.gooofy.arclight.ui

import android.graphics.Bitmap
import coil3.Image
import coil3.toBitmap

internal actual fun artworkPixels(image: Image, side: Int): IntArray? {
    val bitmap = image.toBitmap()
    val readable = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
    val sample = Bitmap.createScaledBitmap(readable, side, side, true)
    return IntArray(side * side).also { sample.getPixels(it, 0, side, 0, 0, side, side) }
}
