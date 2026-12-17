package studio.gooofy.arclight.core.model

enum class LibraryType { Movies, Shows, Collections, Playlists, Mixed }

data class Library(
    val id: LibraryId,
    val sourceId: SourceId,
    val name: String,
    val type: LibraryType,
    val imageUrl: String?,
)
