package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.features.library.presentation.ArtworkTint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtworkTintTest {
    @Test
    fun vividColorsOutweighGreyAndDark() {
        val pixels = IntArray(16) { if (it < 4) RED else if (it < 10) GREY else BLACK }

        val tint = ArtworkTint.of(pixels)!!

        assertTrue(red(tint) > green(tint) * 2 && red(tint) > blue(tint) * 2)
    }

    @Test
    fun tintsShareOneBrightness() {
        val bright = ArtworkTint.of(IntArray(4) { 0xFFFFE680.toInt() })!!
        val dark = ArtworkTint.of(IntArray(4) { 0xFF332D10.toInt() })!!

        assertEquals(maxOf(red(bright), green(bright), blue(bright)), maxOf(red(dark), green(dark), blue(dark)))
    }

    @Test
    fun noPixelsHaveNoTint() {
        assertNull(ArtworkTint.of(IntArray(0)))
    }

    private fun red(argb: Int) = (argb shr 16) and 0xFF
    private fun green(argb: Int) = (argb shr 8) and 0xFF
    private fun blue(argb: Int) = argb and 0xFF

    private companion object {
        const val RED = 0xFFE01010.toInt()
        const val GREY = 0xFF808080.toInt()
        const val BLACK = 0xFF000000.toInt()
    }
}
