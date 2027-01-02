package studio.gooofy.arclight.android.tv

import kotlin.test.Test
import kotlin.test.assertEquals

class TvPlayerRemoteTest {
    @Test
    fun holdingAnArrowSeeksFasterAfterAMoment() {
        assertEquals(listOf(10, 10, 30), listOf(0, 19, 20).map { heldSeekStep(skipSeconds = 10, repeats = it) })
    }
}
