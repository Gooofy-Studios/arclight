package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.testing.testItem
import studio.gooofy.arclight.features.library.presentation.detailBackdropUrl
import studio.gooofy.arclight.features.library.presentation.detailLargePortraitUrl
import studio.gooofy.arclight.features.library.presentation.detailPortraitUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DetailArtworkTest {
    private val episode = testItem("e1", type = MediaItemType.Episode).copy(
        posterUrl = "still",
        thumbUrl = "still",
        seriesPosterUrl = "show poster",
        seriesBackdropUrl = "show backdrop",
        largePortraitArtUrl = "large show poster",
    )

    @Test
    fun episodesUseTheShowsArtwork() {
        assertEquals("show backdrop", episode.detailBackdropUrl(episodesUseShowArt = true))
        assertEquals("show poster", episode.detailPortraitUrl(episodesUseShowArt = true))
        assertEquals("large show poster", episode.detailLargePortraitUrl(episodesUseShowArt = true))
    }

    @Test
    fun episodesUseTheirOwnStillWhenAsked() {
        assertEquals("still", episode.detailBackdropUrl(episodesUseShowArt = false))
        assertEquals("still", episode.detailPortraitUrl(episodesUseShowArt = false))
        assertNull(episode.detailLargePortraitUrl(episodesUseShowArt = false))
    }

    @Test
    fun episodesFallBackToWhateverArtworkThereIs() {
        assertEquals("still", episode.copy(seriesBackdropUrl = null).detailBackdropUrl(episodesUseShowArt = true))
        assertEquals("show poster", episode.copy(thumbUrl = null).detailPortraitUrl(episodesUseShowArt = false))
    }
}
