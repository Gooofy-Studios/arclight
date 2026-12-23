package studio.gooofy.arclight.features.library

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.gooofy.arclight.features.library.presentation.PickLoop

class PickLoopTest {
    private val loop = PickLoop(count = 12)

    @Test
    fun startsOnTheFirstPickWithRoomBothWays() {
        assertEquals(0, loop.pickAt(loop.startPage))
        assertEquals(11, loop.pickAt(loop.startPage - 1))
    }

    @Test
    fun movesForwardFromTheLastPickToTheFirst() {
        val lastPick = loop.startPage + 11

        assertEquals(lastPick + 1, loop.nextPage(lastPick))
        assertEquals(0, loop.pickAt(loop.nextPage(lastPick)))
    }

    @Test
    fun returnsToTheMiddleAfterTheLastPage() {
        assertEquals(loop.startPage, loop.nextPage(loop.pageCount - 1))
    }

    @Test
    fun dialStaysWithinOneLap() {
        assertEquals(2.25, loop.dialAt(loop.startPage + 2.25))
        assertEquals(11.5, loop.dialAt(loop.startPage - 0.5))
    }

    @Test
    fun singlePickDoesNotLoop() {
        val single = PickLoop(count = 1)

        assertEquals(1, single.pageCount)
        assertEquals(0, single.startPage)
        assertEquals(0.0, single.dialAt(-0.2))
    }
}
