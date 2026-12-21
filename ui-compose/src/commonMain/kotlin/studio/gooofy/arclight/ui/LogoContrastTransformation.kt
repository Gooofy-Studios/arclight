package studio.gooofy.arclight.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.Bitmap
import coil3.size.Size
import coil3.transform.Transformation
import studio.gooofy.arclight.features.library.presentation.LogoContrast

internal class LogoContrastTransformation(background: Color) : Transformation() {
    private val backgroundArgb = background.toArgb()

    override val cacheKey = "logoContrast-$backgroundArgb"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap =
        recolored(input) { LogoContrast.readable(it, backgroundArgb) }
}

internal expect fun recolored(bitmap: Bitmap, recolor: (IntArray) -> IntArray?): Bitmap
