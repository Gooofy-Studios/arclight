package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.storage.PreferenceStore

class LibrarySorts(private val store: PreferenceStore) {
    fun sort(target: BrowseTarget): ItemSort {
        val (field, direction) = store.getString(key(target))?.split(SEPARATOR)?.takeIf { it.size == 2 } ?: return ItemSort()
        val sortField = SortField.entries.firstOrNull { it.name == field } ?: return ItemSort()
        return ItemSort(sortField, direction == DESCENDING)
    }

    fun setSort(target: BrowseTarget, sort: ItemSort) {
        store.putString(key(target), "${sort.field.name}$SEPARATOR${if (sort.descending) DESCENDING else ASCENDING}")
    }

    private fun key(target: BrowseTarget) =
        KEY_PREFIX + target.sources.map { "${it.sourceId.value}_${it.parentId.value}" }.sorted().joinToString("+")

    private companion object {
        const val KEY_PREFIX = "library_sort_"
        const val SEPARATOR = ":"
        const val ASCENDING = "asc"
        const val DESCENDING = "desc"
    }
}
