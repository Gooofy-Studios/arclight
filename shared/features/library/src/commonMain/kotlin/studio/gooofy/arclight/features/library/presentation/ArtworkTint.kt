package studio.gooofy.arclight.features.library.presentation

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object ArtworkTint {
    const val SAMPLE_SIZE = 8

    private const val MIN_WEIGHT = 0.05
    private const val BRIGHTNESS = 0.6
    private const val MAX_SATURATION = 0.7
    private const val SATURATION_BOOST = 1.3

    fun of(argbPixels: IntArray): Int? {
        val weighted = argbPixels.map(::Rgb).map { it to it.vividness + MIN_WEIGHT }
        val total = weighted.sumOf { it.second }
        if (total == 0.0) return null
        val average = Rgb(
            red = weighted.sumOf { (rgb, weight) -> rgb.red * weight } / total,
            green = weighted.sumOf { (rgb, weight) -> rgb.green * weight } / total,
            blue = weighted.sumOf { (rgb, weight) -> rgb.blue * weight } / total,
        )
        return average.toned().argb
    }

    private fun Rgb.toned(): Rgb = Hsv.of(this).let { hsv ->
        hsv.copy(saturation = min(hsv.saturation * SATURATION_BOOST, MAX_SATURATION), value = BRIGHTNESS).rgb
    }

    private data class Rgb(val red: Double, val green: Double, val blue: Double) {
        constructor(argb: Int) : this(channel(argb, 16), channel(argb, 8), channel(argb, 0))

        val vividness: Double get() = Hsv.of(this).let { it.saturation * it.value }

        val argb: Int get() = (0xFF shl 24) or (byte(red) shl 16) or (byte(green) shl 8) or byte(blue)
    }

    private data class Hsv(val hue: Double, val saturation: Double, val value: Double) {
        val rgb: Rgb
            get() {
                val sector = hue / 60.0
                val chroma = value * saturation
                val second = chroma * (1 - abs(sector % 2 - 1))
                val floor = value - chroma
                val (red, green, blue) = when (sector.toInt()) {
                    0 -> Triple(chroma, second, 0.0)
                    1 -> Triple(second, chroma, 0.0)
                    2 -> Triple(0.0, chroma, second)
                    3 -> Triple(0.0, second, chroma)
                    4 -> Triple(second, 0.0, chroma)
                    else -> Triple(chroma, 0.0, second)
                }
                return Rgb(red + floor, green + floor, blue + floor)
            }

        companion object {
            fun of(rgb: Rgb): Hsv {
                val high = max(rgb.red, max(rgb.green, rgb.blue))
                val low = min(rgb.red, min(rgb.green, rgb.blue))
                val chroma = high - low
                val hue = when {
                    chroma == 0.0 -> 0.0
                    high == rgb.red -> 60 * ((rgb.green - rgb.blue) / chroma).mod(6.0)
                    high == rgb.green -> 60 * ((rgb.blue - rgb.red) / chroma + 2)
                    else -> 60 * ((rgb.red - rgb.green) / chroma + 4)
                }
                return Hsv(hue, if (high == 0.0) 0.0 else chroma / high, high)
            }
        }
    }
}

internal fun channel(argb: Int, shift: Int): Double = ((argb shr shift) and 0xFF) / 255.0

internal fun byte(channel: Double): Int = (channel.coerceIn(0.0, 1.0) * 255).toInt()
