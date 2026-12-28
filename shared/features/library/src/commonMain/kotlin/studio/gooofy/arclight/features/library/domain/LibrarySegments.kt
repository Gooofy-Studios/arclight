package studio.gooofy.arclight.features.library.domain

import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.SourceId

data class LibrarySegment(val title: String, val target: BrowseTarget, val pin: SegmentPin = SegmentPin.None)

enum class SegmentPin { Always, Wide, None }

object LibrarySegments {
    fun separate(libraries: List<Library>, serverName: (SourceId) -> String): List<LibrarySegment> {
        val own = libraries.filter { it.type in OWN_SEGMENT_TYPES }
        val main = listOfNotNull(own.firstOrNull { it.type == LibraryType.Movies }, own.firstOrNull { it.type == LibraryType.Shows })
        val repeated = own.groupingBy { it.name.lowercase() }.eachCount().filterValues { it > 1 }.keys
        fun segment(library: Library, pin: SegmentPin) = LibrarySegment(
            if (library.name.lowercase() in repeated) "${library.name} (${serverName(library.sourceId)})" else library.name,
            LibraryGroup(library.name, library.type, listOf(library)).browseTarget,
            pin,
        )
        val groups = LibraryGroup.group(libraries)
        return main.map { segment(it, SegmentPin.Always) } +
            listOfNotNull(collections(target(mainGroups(groups, LibraryType.Movies, MOVIES)))) +
            (own - main.toSet()).map { segment(it, SegmentPin.None) } +
            listOfNotNull(playlists(groups))
    }

    fun merged(libraries: List<Library>): List<LibrarySegment> {
        val groups = LibraryGroup.group(libraries)
        val movieGroups = mainGroups(groups, LibraryType.Movies, MOVIES)
        val showGroups = mainGroups(groups, LibraryType.Shows, SHOWS)
        val movies = target(movieGroups)
        val shows = target(showGroups)
        val others = groups
            .filter { it.type in OWN_SEGMENT_TYPES && it !in movieGroups && it !in showGroups }
            .map { LibrarySegment(it.name, it.browseTarget) }
        return listOfNotNull(
            movies?.let { LibrarySegment(MOVIES, it, SegmentPin.Always) },
            shows?.let { LibrarySegment(SHOWS, it, SegmentPin.Always) },
            collections(movies),
        ) + others + listOfNotNull(playlists(groups))
    }

    private fun collections(movies: BrowseTarget?) = movies?.let { LibrarySegment(COLLECTIONS, it.collections, SegmentPin.Wide) }

    private fun playlists(groups: List<LibraryGroup>) =
        target(groups.filter { it.type == LibraryType.Playlists })?.let { LibrarySegment(PLAYLISTS, it) }

    private fun mainGroups(groups: List<LibraryGroup>, type: LibraryType, name: String): List<LibraryGroup> {
        val candidates = groups.filter { it.type == type }.sortedByDescending { it.name.equals(name, ignoreCase = true) }
        val covered = mutableSetOf<SourceId>()
        return candidates.filter { group ->
            val sources = group.libraries.map { it.sourceId }
            sources.none { it in covered }.also { if (it) covered += sources }
        }
    }

    private fun target(groups: List<LibraryGroup>): BrowseTarget? {
        val targets = groups.map { it.browseTarget }
        return targets.firstOrNull()?.copy(sources = targets.flatMap { it.sources })
    }

    private val OWN_SEGMENT_TYPES = setOf(LibraryType.Movies, LibraryType.Shows, LibraryType.Mixed)
    private const val MOVIES = "Movies"
    private const val SHOWS = "Shows"
    private const val COLLECTIONS = "Collections"
    private const val PLAYLISTS = "Playlists"
}
