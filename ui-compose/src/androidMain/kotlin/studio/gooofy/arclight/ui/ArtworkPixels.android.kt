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

internal actual fun recolored(bitmap: Bitmap, recolor: (IntArray) -> IntArray?): Bitmap {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return recolor(pixels)?.let { Bitmap.createBitmap(it, bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888) } ?: bitmap
}
