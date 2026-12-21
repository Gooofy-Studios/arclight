package studio.gooofy.arclight.ui

import coil3.Bitmap
import coil3.Image

internal actual fun artworkPixels(image: Image, side: Int): IntArray? = null

internal actual fun recolored(bitmap: Bitmap, recolor: (IntArray) -> IntArray?): Bitmap = bitmap
