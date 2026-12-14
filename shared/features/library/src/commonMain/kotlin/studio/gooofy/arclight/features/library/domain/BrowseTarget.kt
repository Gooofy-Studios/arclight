package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId

data class BrowseSource(val sourceId: SourceId, val parentId: ItemId)

data class BrowseTarget(val sources: List<BrowseSource>, val itemTypes: Set<MediaItemType> = emptySet()) {
    companion object {
        fun folder(item: MediaItem) = BrowseTarget(listOf(BrowseSource(item.sourceId, item.id)))
    }
}
