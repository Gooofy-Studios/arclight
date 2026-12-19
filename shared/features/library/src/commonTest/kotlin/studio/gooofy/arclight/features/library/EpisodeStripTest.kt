package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.features.library.presentation.episodeStripStart
import kotlin.test.Test
import kotlin.test.assertEquals

class EpisodeStripTest {
    private val episodes = (1..10).map { testItem(id = "$it") }

    @Test
    fun startsAtTheCurrentEpisode() {
        assertEquals(6, episodeStripStart(episodes, ItemId("7")))
        assertEquals(0, episodeStripStart(episodes, null))
    }

}
