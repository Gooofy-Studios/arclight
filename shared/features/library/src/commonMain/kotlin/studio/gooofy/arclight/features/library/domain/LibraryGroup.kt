package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaItemType

data class LibraryGroup(val name: String, val type: LibraryType, val libraries: List<Library>) {
    val imageUrl: String? get() = libraries.firstNotNullOfOrNull { it.imageUrl }

    val browseTarget: BrowseTarget
        get() = BrowseTarget(libraries.map { BrowseSource(it.sourceId, it.itemId) }, type.titleTypes)

    companion object {
        fun group(libraries: List<Library>): List<LibraryGroup> =
            libraries.groupBy { it.name.trim().lowercase() }.values
                .map { members -> LibraryGroup(members.first().name, members.map { it.type }.distinct().singleOrNull() ?: LibraryType.Mixed, members) }
                .mainLibrariesFirst()

        private fun List<LibraryGroup>.mainLibrariesFirst(): List<LibraryGroup> {
            val main = listOfNotNull(firstOrNull { it.type == LibraryType.Movies }, firstOrNull { it.type == LibraryType.Shows })
            return main + (this - main.toSet())
        }
    }
}

private val LibraryType.titleTypes: Set<MediaItemType>
    get() = when (this) {
        LibraryType.Movies -> setOf(MediaItemType.Movie)
        LibraryType.Shows -> setOf(MediaItemType.Series)
        LibraryType.Collections -> setOf(MediaItemType.Collection)
        LibraryType.Playlists -> emptySet()
        LibraryType.Mixed -> setOf(MediaItemType.Movie, MediaItemType.Series, MediaItemType.Video)
    }

val Library.itemId: ItemId get() = ItemId(id.value)
