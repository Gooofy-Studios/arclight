package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.SourceId

data class LibrarySegment(val title: String, val target: BrowseTarget, val pin: SegmentPin = SegmentPin.None)

enum class SegmentPin { Always, Wide, None }

object LibrarySegments {
    fun from(groups: List<LibraryGroup>): List<LibrarySegment> {
        val movieGroups = mainGroups(groups, LibraryType.Movies, MOVIES)
        val showGroups = mainGroups(groups, LibraryType.Shows, SHOWS)
        val movies = merged(movieGroups)
        val shows = merged(showGroups)
        val playlists = merged(groups.filter { it.type == LibraryType.Playlists })
        val others = groups
            .filter { it.type in OWN_SEGMENT_TYPES && it !in movieGroups && it !in showGroups }
            .map { LibrarySegment(it.name, it.browseTarget) }
        return listOfNotNull(
            movies?.let { LibrarySegment(MOVIES, it, SegmentPin.Always) },
            shows?.let { LibrarySegment(SHOWS, it, SegmentPin.Always) },
            movies?.let { LibrarySegment(COLLECTIONS, it.collections, SegmentPin.Wide) },
        ) + others + listOfNotNull(playlists?.let { LibrarySegment(PLAYLISTS, it) })
    }

    private fun mainGroups(groups: List<LibraryGroup>, type: LibraryType, name: String): List<LibraryGroup> {
        val candidates = groups.filter { it.type == type }.sortedByDescending { it.name.equals(name, ignoreCase = true) }
        val covered = mutableSetOf<SourceId>()
        return candidates.filter { group ->
            val sources = group.libraries.map { it.sourceId }
            sources.none { it in covered }.also { if (it) covered += sources }
        }
    }

    private fun merged(groups: List<LibraryGroup>): BrowseTarget? {
        val targets = groups.map { it.browseTarget }
        return targets.firstOrNull()?.copy(sources = targets.flatMap { it.sources })
    }

    private val OWN_SEGMENT_TYPES = setOf(LibraryType.Movies, LibraryType.Shows, LibraryType.Mixed)
    private const val MOVIES = "Movies"
    private const val SHOWS = "Shows"
    private const val COLLECTIONS = "Collections"
    private const val PLAYLISTS = "Playlists"
}
