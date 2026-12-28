package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceConnector
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.player.LibraryChanges
import studio.gooofy.arclight.core.player.PickedArtwork
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.library.domain.LibraryRepository

internal class DefaultLibraryRepository(
    private val sources: SourceAccess,
    private val sessionStore: SessionStore,
    private val libraryChanges: LibraryChanges = LibraryChanges(),
    private val pickedArtwork: PickedArtwork = PickedArtwork.None,
) : LibraryRepository {
    private val _reconnected = MutableSharedFlow<SourceId>(extraBufferCapacity = RECONNECTED_BUFFER)
    private val unreachable = MutableStateFlow(emptySet<SourceId>())
    private val artworkEditing = mutableMapOf<SourceId, Boolean>()
    private val titleIndex = mutableMapOf<SourceId, List<MediaItem>>()

    override val sessions = sessionStore.sessions
    override val changes: SharedFlow<ItemId> = libraryChanges.items
    override val reconnected: SharedFlow<SourceId> = _reconnected.asSharedFlow()
    override val artworkServerChanges: Flow<Unit> =
        merge(pickedArtwork.serverChanges, reconnected.filter { it == pickedArtwork.chosenServer }.map {})

    override suspend fun libraries(sourceId: SourceId) = try {
        sources.withSource(sourceId) { libraries(it) }.also { noteReached(sourceId) }
    } catch (e: AppException) {
        unreachable.update { it + sourceId }
        throw e
    }

    override suspend fun items(
        sourceId: SourceId,
        parentId: ItemId,
        startIndex: Int,
        itemTypes: Set<MediaItemType>,
        sort: ItemSort?,
        filters: ItemFilters,
    ) = sources.withSource(sourceId) { items(it, ItemQuery(parentId, startIndex, PAGE_SIZE, itemTypes, sort, filters)) }.let { it.copy(items = withPicked(it.items)) }

    override suspend fun count(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>, filters: ItemFilters) =
        sources.withSource(sourceId) { items(it, ItemQuery(parentId, limit = 0, itemTypes = itemTypes, filters = filters)).totalCount }

    override suspend fun genres(sourceId: SourceId, parentId: ItemId, itemTypes: Set<MediaItemType>) =
        sources.withSource(sourceId) { genres(it, parentId, itemTypes) }

    override suspend fun itemsWithIds(sourceId: SourceId, ids: List<ItemId>) = titlesFrom(sourceId) { session ->
        ids.chunked(PAGE_SIZE).flatMap { items(session, ItemQuery(parentId = null, limit = PAGE_SIZE, ids = it)).items }
    }

    override suspend fun item(sourceId: SourceId, itemId: ItemId) =
        titlesFrom(sourceId) { listOf(item(it, itemId)) }.single()

    override suspend fun itemsWithProviderIds(sourceId: SourceId, type: MediaItemType, providerIds: Map<String, String>) =
        titlesFrom(sourceId) { itemsWithProviderIds(it, type, providerIds) }

    override suspend fun extras(sourceId: SourceId, itemId: ItemId) =
        titlesFrom(sourceId) { extras(it, itemId) }

    override suspend fun collectionsContaining(sourceId: SourceId, itemId: ItemId) =
        titlesFrom(sourceId) { collectionsContaining(it, itemId) }

    override suspend fun playlistItems(sourceId: SourceId, playlistId: ItemId) =
        titlesFrom(sourceId) { playlistItems(it, playlistId) }

    override suspend fun episodes(sourceId: SourceId, seriesId: ItemId, seasonId: ItemId?) =
        titlesFrom(sourceId) { episodes(it, seriesId, seasonId) }

    override suspend fun similar(sourceId: SourceId, itemId: ItemId) =
        titlesFrom(sourceId) { similar(it, itemId, ROW_SIZE) }

    override suspend fun person(sourceId: SourceId, personId: ItemId) =
        sources.withSource(sourceId) { person(it, personId) }

    override suspend fun personItems(sourceId: SourceId, personId: ItemId) =
        titlesFrom(sourceId) { personItems(it, personId) }

    override suspend fun nextEpisode(sourceId: SourceId, seriesId: ItemId) =
        titlesFrom(sourceId) { nextUp(it, limit = 1, seriesId = seriesId) }.firstOrNull()

    override suspend fun setPlayed(sourceId: SourceId, itemId: ItemId, played: Boolean) =
        changing(itemId) { sources.withSource(sourceId) { setPlayed(it, itemId, played) } }

    override suspend fun setFavorite(sourceId: SourceId, itemId: ItemId, favorite: Boolean) =
        changing(itemId) { sources.withSource(sourceId) { setFavorite(it, itemId, favorite) } }

    override suspend fun collections(sourceId: SourceId) =
        titlesFrom(sourceId) { items(it, ItemQuery(parentId = null, limit = PAGE_SIZE, itemTypes = setOf(MediaItemType.Collection), sort = ItemSort())).items }

    override suspend fun favorites(sourceId: SourceId) =
        titlesFrom(sourceId) { items(it, ItemQuery(parentId = null, limit = PAGE_SIZE, itemTypes = FAVORITE_TYPES, sort = ItemSort(), filters = ItemFilters(isFavorite = true))).items }

    override suspend fun addToCollection(sourceId: SourceId, collectionId: ItemId, itemId: ItemId) =
        changing(itemId) { sources.withSource(sourceId) { addToCollection(it, collectionId, itemId) } }

    override suspend fun createCollection(sourceId: SourceId, name: String, itemId: ItemId?) {
        sources.withSource(sourceId) { createCollection(it, name, itemId) }
        itemId?.let { libraryChanges.changed(it) }
    }

    override suspend fun canChangeArtwork(sourceId: SourceId): Boolean = artworkEditing[sourceId] ?: try {
        sources.withSource(sourceId) { canChangeArtwork(it) }.also { artworkEditing[sourceId] = it }
    } catch (_: AppException) {
        false
    }

    override suspend fun artworkOptions(sourceId: SourceId, itemId: ItemId, kind: ArtworkKind) =
        sources.withSource(sourceId) { artworkOptions(it, itemId, kind) }

    override suspend fun setArtwork(copies: List<MediaItem>, targets: Set<SourceId>, kind: ArtworkKind, option: ArtworkOption): Set<SourceId> {
        val saved = saveArtwork(copies.filter { it.sourceId in targets }, kind, option)
        pickedArtwork.remember(kind, saved, others = copies - saved.toSet())
        copies.forEach { libraryChanges.changed(it.id) }
        return targets - saved.map { it.sourceId }.toSet()
    }

    private suspend fun saveArtwork(copies: List<MediaItem>, kind: ArtworkKind, option: ArtworkOption): List<MediaItem> {
        val results = coroutineScope {
            copies.map { copy ->
                async {
                    try {
                        sources.withSource(copy.sourceId) { setArtwork(it, copy.id, kind, option) }
                        Result.success(copy)
                    } catch (e: AppException) {
                        Result.failure(e)
                    }
                }
            }.awaitAll()
        }
        return results.mapNotNull { it.getOrNull() }.ifEmpty { throw results.firstNotNullOf { it.exceptionOrNull() } }
    }

    override suspend fun continueWatching(sourceId: SourceId) =
        titlesFrom(sourceId) { continueWatching(it, CONTINUE_WATCHING_SIZE) }

    override suspend fun nextUp(sourceId: SourceId, limit: Int) =
        titlesFrom(sourceId) { nextUp(it, limit) }

    override suspend fun recentlyAdded(sourceId: SourceId, parentId: ItemId) =
        titlesFrom(sourceId) { recentlyAdded(it, ROW_SIZE, parentId) }

    override suspend fun unwatchedPicks(sourceId: SourceId, limit: Int) =
        titlesFrom(sourceId) { unwatchedPicks(it, limit) }

    override suspend fun search(sourceId: SourceId, term: String) =
        titlesFrom(sourceId) { search(it, term, SEARCH_SIZE) }

    override fun cachedTitles(sourceId: SourceId): List<MediaItem> = titleIndex[sourceId].orEmpty()

    override suspend fun titles(sourceId: SourceId): List<MediaItem> =
        titlesFrom(sourceId) { titles(it) }.also { titleIndex[sourceId] = it }

    override suspend fun people(sourceId: SourceId, term: String) =
        sources.withSource(sourceId) { people(it, term, PEOPLE_SIZE) }

    override fun removeServer(sourceId: SourceId) = sessionStore.remove(sourceId)

    private suspend fun titlesFrom(sourceId: SourceId, load: suspend SourceConnector.(SourceSession) -> List<MediaItem>): List<MediaItem> =
        withPicked(sources.withSource(sourceId, load))

    private suspend fun withPicked(items: List<MediaItem>): List<MediaItem> = pickedArtwork.applyTo(items, unreachable.value)

    private suspend fun changing(itemId: ItemId, change: suspend () -> Unit) {
        change()
        libraryChanges.changed(itemId)
    }

    private fun noteReached(sourceId: SourceId) {
        val wasUnreachable = sourceId in unreachable.getAndUpdate { it - sourceId }
        if (wasUnreachable) _reconnected.tryEmit(sourceId)
    }

    private companion object {
        const val PAGE_SIZE = 100
        const val ROW_SIZE = 20
        const val CONTINUE_WATCHING_SIZE = 50
        const val SEARCH_SIZE = 60
        const val PEOPLE_SIZE = 12
        const val RECONNECTED_BUFFER = 16
        val FAVORITE_TYPES = setOf(MediaItemType.Movie, MediaItemType.Series, MediaItemType.Episode, MediaItemType.Collection)
    }
}
