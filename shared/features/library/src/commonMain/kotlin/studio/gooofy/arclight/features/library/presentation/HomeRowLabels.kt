package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.features.library.domain.HomeRow

val HomeRow.title: String
    get() = when (this) {
        HomeRow.ContinueWatching -> "Continue watching"
        is HomeRow.RecentlyAdded -> "Recently added in $library"
        is HomeRow.Filtered -> "${filters.labels.joinToString(", ")} in $library"
        is HomeRow.Folder -> name
    }

internal fun HomeRow.subtitle(serverNames: (HomeRow) -> List<String>): String = when (this) {
    HomeRow.ContinueWatching -> "What you're watching and the next episode of your shows"
    is HomeRow.RecentlyAdded, is HomeRow.Filtered -> serverNames(this).joinToString(", ").ifEmpty { MISSING }
    is HomeRow.Folder -> serverNames(this).firstOrNull()?.let { "${if (isPlaylist) "Playlist" else "Collection"} on $it" } ?: MISSING
}

private const val MISSING = "Not on your servers right now"
