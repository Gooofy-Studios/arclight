package studio.gooofy.arclight.ui.components

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativePaint

private const val RADIUS_PER_SIGMA = 1.732f

internal actual fun Paint.blur(sigma: Float) {
    // Hardware canvases ignore mask filters before Android 9, which would leave a hard-edged halo.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) alpha = 0f
    nativePaint.maskFilter = BlurMaskFilter(sigma * RADIUS_PER_SIGMA, BlurMaskFilter.Blur.NORMAL)
}
