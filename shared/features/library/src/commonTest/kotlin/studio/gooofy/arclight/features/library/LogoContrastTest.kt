package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.features.library.presentation.LogoContrast
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val White = 0xFFFFFFFF.toInt()
private val Black = 0xFF000000.toInt()
private val Red = 0xFFFF0000.toInt()
private val Navy = 0xFF0A1440.toInt()
private val Cream = 0xFFF0E8DE.toInt()
private val Charcoal = 0xFF14100D.toInt()
private const val PIXELS = 700

class LogoContrastTest {
    @Test
    fun aWhiteLogoTurnsBlackOnALightPage() {
        assertEquals(Black, assertNotNull(LogoContrast.readable(logo { White }, Cream)).first())
    }

    @Test
    fun aDarkBlueLogoIsLitOnADarkPage() {
        val lit = assertNotNull(LogoContrast.readable(logo { Navy }, Charcoal)).first()
        assertEquals(true, (lit and 0xFF) > 0xA0)
    }

    @Test
    fun strongColorsKeepTheirColorWhenTheRestIsFlipped() {
        val readable = assertNotNull(LogoContrast.readable(logo { if (it < PIXELS / 2) White else Red }, Cream))
        assertEquals(Black, readable.first())
        assertEquals(Red, readable.last())
    }

    @Test
    fun readableLogosAreLeftAlone() {
        assertNull(LogoContrast.readable(logo { White }, Charcoal))
        assertNull(LogoContrast.readable(logo { if (it < PIXELS / 4) White else Black }, Cream))
    }

    @Test
    fun transparentPixelsAreIgnored() {
        assertNull(LogoContrast.readable(logo { if (it < PIXELS / 2) 0x00FFFFFF else Red }, Cream))
    }

    private fun logo(pixel: (Int) -> Int) = IntArray(PIXELS, pixel)
}
