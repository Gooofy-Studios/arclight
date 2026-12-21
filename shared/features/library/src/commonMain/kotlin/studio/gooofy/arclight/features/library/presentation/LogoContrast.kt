package studio.gooofy.arclight.features.library.presentation

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object LogoContrast {
    private const val MIN_CONTRAST = 1.8
    private const val MAX_FADED_SHARE = 0.35
    private const val SAMPLE_STRIDE = 7
    private const val VISIBLE_ALPHA = 0.5

    fun readable(argbPixels: IntArray, backgroundArgb: Int): IntArray? {
        val background = luminance(backgroundArgb)
        val faded = argbPixels.fadedShare(background)
        if (faded <= MAX_FADED_SHARE) return null
        return IntArray(argbPixels.size) { flipped(argbPixels[it]) }.takeIf { it.fadedShare(background) < faded }
    }

    private fun IntArray.fadedShare(background: Double): Double {
        var visible = 0
        var faded = 0
        for (index in indices step SAMPLE_STRIDE) {
            if (channel(this[index], ALPHA_SHIFT) < VISIBLE_ALPHA) continue
            visible++
            if (contrast(luminance(this[index]), background) < MIN_CONTRAST) faded++
        }
        return if (visible == 0) 0.0 else faded.toDouble() / visible
    }

    private fun flipped(argb: Int): Int {
        val red = channel(argb, RED_SHIFT)
        val green = channel(argb, GREEN_SHIFT)
        val blue = channel(argb, BLUE_SHIFT)
        val high = max(red, max(green, blue))
        val low = min(red, min(green, blue))
        val shift = (1 - (high + low)) * (1 - (high - low))
        return (argb and ALPHA_MASK) or
            (byte(red + shift) shl RED_SHIFT) or
            (byte(green + shift) shl GREEN_SHIFT) or
            byte(blue + shift)
    }

    private fun contrast(first: Double, second: Double): Double =
        (max(first, second) + 0.05) / (min(first, second) + 0.05)

    private fun luminance(argb: Int): Double =
        0.2126 * linear(channel(argb, RED_SHIFT)) + 0.7152 * linear(channel(argb, GREEN_SHIFT)) + 0.0722 * linear(channel(argb, BLUE_SHIFT))

    private fun linear(channel: Double): Double =
        if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}

private const val ALPHA_SHIFT = 24
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BLUE_SHIFT = 0
private const val ALPHA_MASK = 0xFF shl ALPHA_SHIFT
