package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SourceId

data class BrowseSource(val sourceId: SourceId, val parentId: ItemId)

data class BrowseTarget(
    val sources: List<BrowseSource>,
    val itemTypes: Set<MediaItemType> = emptySet(),
    val defaultSort: ItemSort? = null,
    val filters: ItemFilters = ItemFilters(),
    val fixedGenres: Set<String> = emptySet(),
) {
    internal fun applied(filters: ItemFilters): ItemFilters = if (fixedGenres.isEmpty()) filters else filters.copy(genres = fixedGenres)

    val offersCollections: Boolean get() = itemTypes == setOf(MediaItemType.Movie)
    val collections: BrowseTarget get() = copy(itemTypes = setOf(MediaItemType.Collection), defaultSort = ItemSort())

    companion object {
        fun folder(item: MediaItem) = BrowseTarget(
            listOf(BrowseSource(item.sourceId, item.id)),
            defaultSort = ItemSort(SortField.ReleaseDate, descending = false).takeIf { item.type == MediaItemType.Collection },
        )
    }
}
