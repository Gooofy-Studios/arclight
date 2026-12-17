package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType

enum class CountNoun(private val singular: String, private val plural: String) {
    Movie("movie", "movies"),
    Show("show", "shows"),
    Season("season", "seasons"),
    Episode("episode", "episodes"),
    Collection("collection", "collections"),
    Playlist("playlist", "playlists"),
    Item("item", "items"),
    ;

    fun label(count: Int): String = "$count ${if (count == 1) singular else plural}"

    companion object {
        fun of(items: List<MediaItem>): CountNoun = when (items.map { it.type }.distinct().singleOrNull()) {
            MediaItemType.Movie -> Movie
            MediaItemType.Series -> Show
            MediaItemType.Season -> Season
            MediaItemType.Episode -> Episode
            MediaItemType.Collection -> Collection
            MediaItemType.Playlist -> Playlist
            else -> Item
        }
    }
}
