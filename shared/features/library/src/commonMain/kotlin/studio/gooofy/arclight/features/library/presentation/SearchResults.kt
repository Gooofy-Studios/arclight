package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.domain.TextMatch
import studio.gooofy.arclight.features.library.domain.TitleMatch
import studio.gooofy.arclight.features.library.domain.itemId
import studio.gooofy.arclight.features.library.domain.matchTitle

data class SearchHit(val item: MediaItem, val match: TextMatch?)

data class PersonHit(val person: Person, val sourceId: SourceId, val match: TextMatch?)

data class BestMatch(val hit: SearchHit, val badges: List<String> = emptyList(), val playTarget: MediaItem? = null) {
    val detail: String?
        get() = if (hit.item.type == MediaItemType.Series) listOfNotNull("Show", hit.item.searchDetail).joinToString(", ") else hit.item.searchDetail
}

data class GenreTile(val name: String, val imageUrl: String?, val target: BrowseTarget)

val MediaItem.searchDetail: String?
    get() = when (type) {
        MediaItemType.Series -> listOfNotNull(year?.toString(), details.seasonCount?.takeIf { it > 0 }?.let(CountNoun.Season::label)).joinToString(", ").ifEmpty { null }
        else -> searchLabel
    }

internal fun MediaItem.isSameAs(other: MediaItem): Boolean = sourceId == other.sourceId && id == other.id

internal fun List<SearchHit>.keeping(merged: List<MediaItem>): List<SearchHit> {
    val primaries = merged.associateBy { it.sourceId to it.id }
    return mapNotNull { hit -> primaries[hit.item.sourceId to hit.item.id]?.let { hit.copy(item = it) } }
}

internal fun matchName(name: String, term: String): TextMatch? = matchTitle(name, term)?.highlight

internal class SearchIndex {
    private val titles = mutableMapOf<SourceId, List<MediaItem>>()
    private val libraries = mutableMapOf<SourceId, List<Library>>()
    private var sources = emptySet<SourceId>()

    fun dropMissingServers(current: Set<SourceId>): Boolean {
        val missing = sources - current
        sources = current
        titles -= missing
        libraries -= missing
        return missing.isNotEmpty()
    }

    fun update(sourceId: SourceId, items: List<MediaItem>) {
        if (sourceId in sources && items.isNotEmpty()) titles[sourceId] = items
    }

    fun find(itemId: ItemId): List<MediaItem> = titles.values.flatten().filter { it.id == itemId }

    fun replace(item: MediaItem) {
        titles[item.sourceId] = titles[item.sourceId].orEmpty().map { if (it.isSameAs(item)) item else it }
    }

    fun updateLibraries(sourceId: SourceId, all: List<Library>) {
        if (sourceId in sources) libraries[sourceId] = all.filter { it.type.holdsTitles }
    }

    fun match(term: String, serverResults: List<MediaItem>): List<SearchHit> {
        val known = titles.values.flatten()
        val extra = serverResults.filter { it.type in TITLE_TYPES && known.none(it::isSameAs) }
        val ranked = known.mapNotNull { item -> rank(item, term)?.let { item to it } } +
            extra.map { item -> item to (rank(item, term) ?: TitleMatch(SERVER_MATCH_SCORE, highlight = null)) }
        return ranked
            .sortedWith(
                compareByDescending<Pair<MediaItem, TitleMatch>> { it.second.score }
                    .thenBy { it.first.title.length }
                    .thenByDescending { it.first.details.communityRating ?: 0.0 },
            )
            .map { (item, match) -> SearchHit(item, match.highlight) }
            .take(MAX_TITLES)
    }

    fun matchEpisodes(term: String, serverResults: List<MediaItem>): List<SearchHit> =
        serverResults.filter { it.type == MediaItemType.Episode }.map { SearchHit(it, matchTitle(it.title, term)?.highlight) }

    fun genres(): List<GenreTile> {
        val items = titles.values.flatten()
        val counts = items.flatMap { it.genreTiles }.groupingBy { it }.eachCount()
        val usedImages = mutableSetOf<String>()
        return counts.entries.sortedByDescending { it.value }.take(GENRE_TILE_COUNT).map { (tile, _) ->
            val image = items.filter { tile in it.genreTiles }
                .sortedByDescending { it.details.communityRating ?: 0.0 }
                .firstNotNullOfOrNull { item -> item.backdropUrl?.takeIf { it !in usedImages } }
            image?.let(usedImages::add)
            GenreTile(tile, image, genreTarget(items.flatMap { it.details.genres }.filterTo(mutableSetOf()) { it.tileName == tile }))
        }
    }

    private fun genreTarget(genres: Set<String>) = BrowseTarget(
        libraries.values.flatten().map { BrowseSource(it.sourceId, it.itemId) },
        TITLE_TYPES,
        fixedGenres = genres,
    )

    private fun rank(item: MediaItem, term: String): TitleMatch? {
        val byTitle = matchTitle(item.title, term)
        val best = listOfNotNull(byTitle, matchTitle(item.sortName, term)).maxByOrNull { it.score }
        return best?.copy(highlight = byTitle?.highlight)
    }

    private companion object {
        val TITLE_TYPES = setOf(MediaItemType.Movie, MediaItemType.Series)
        const val MAX_TITLES = 40
        const val SERVER_MATCH_SCORE = 0.3
        const val GENRE_TILE_COUNT = 6
    }
}

private val MediaItem.genreTiles: Set<String> get() = details.genres.mapTo(mutableSetOf()) { it.tileName }

private val String.tileName: String get() = MERGED_GENRES[this] ?: this

private val MERGED_GENRES = mapOf("Thriller" to "Horror")

private val LibraryType.holdsTitles: Boolean
    get() = this == LibraryType.Movies || this == LibraryType.Shows || this == LibraryType.Mixed
