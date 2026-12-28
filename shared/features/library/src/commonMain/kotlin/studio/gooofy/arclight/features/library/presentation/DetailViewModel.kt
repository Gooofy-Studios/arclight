package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ExtraKind
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.OnlineRatings
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.model.allCopies
import studio.gooofy.arclight.core.model.withCopies
import studio.gooofy.arclight.core.player.TitleCopyFinder
import studio.gooofy.arclight.core.player.TitleRatings
import studio.gooofy.arclight.core.player.TrackChoiceProvider
import studio.gooofy.arclight.core.player.TrackChoices
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.core.player.VersionOption
import studio.gooofy.arclight.features.library.domain.LibraryRepository

data class DetailState(
    val item: MediaItem? = null,
    val error: AppError? = null,
    val tracks: TrackChoices? = null,
    val seasons: List<MediaItem> = emptyList(),
    val seasonId: ItemId? = null,
    val seasonItems: List<MediaItem> = emptyList(),
    val nextEpisode: MediaItem? = null,
    val extras: List<MediaItem> = emptyList(),
    val collections: List<MediaItem> = emptyList(),
    val similar: List<MediaItem> = emptyList(),
    val series: MediaItem? = null,
    val ratings: TitleRatings = TitleRatings(),
    val canChangeArtwork: Boolean = false,
) {
    val trailer: MediaItem? get() = extras.firstOrNull { it.details.extraKind == ExtraKind.Trailer }
    val extrasRow: List<MediaItem> get() = extras - setOfNotNull(trailer)
    val remoteTrailerUrl: String? get() = item?.details?.remoteTrailerUrl?.takeIf { trailer == null }
    val remoteTrailerVideoId: String? get() = remoteTrailerUrl?.let(::youTubeVideoId)

    val moreEntries: List<DetailMoreEntry>
        get() = listOfNotNull(
            DetailMoreEntry.AddToCollection.takeIf { item?.type == MediaItemType.Movie },
            DetailMoreEntry.ChangeArtwork.takeIf { canChangeArtwork && item?.hasArtworkOptions == true },
        ) + (listOfNotNull(series) + collections).map(DetailMoreEntry::Open)

    val episodes: List<MediaItem> get() = seasonItems - seasonExtras.toSet()
    val episodesError: AppError? get() = error.takeIf { item?.type == MediaItemType.Series && seasonItems.isEmpty() }
    val seasonExtras: List<MediaItem>
        get() = if (seasonItems.any { it.episodeNumber != null }) seasonItems.filter { it.episodeNumber == null } else emptyList()

    val playTarget: MediaItem?
        get() = if (item?.type == MediaItemType.Series) nextEpisode else versionOwner

    val versionOwner: MediaItem? get() = item?.let(::chosenCopy)

    val versionNote: String get() = "Arclight picks the best one for this device. You can change it for this $titleNoun."
    val remembersVersionLabel: String get() = "Remember for this $titleNoun"
    private val titleNoun: String get() = if (item?.type == MediaItemType.Episode) "episode" else "movie"

    val canRestart: Boolean get() = playTarget?.isResumable == true

    fun start(fromBeginning: Boolean = false) = PlaybackStart(tracks?.selection, fromBeginning, keepsCopy = tracks?.isChosen == true)

    private fun chosenCopy(item: MediaItem): MediaItem {
        val version = tracks?.selectedVersion ?: return item
        if (version.isOn(item)) return item
        return item.allCopies.firstOrNull { version.isOn(it) }?.copy(userData = item.userData) ?: item
    }

    val extraStart: PlaybackStart get() = PlaybackStart(isExtra = true)
}

sealed interface DetailMoreEntry {
    val label: String

    data object AddToCollection : DetailMoreEntry {
        override val label = "Add to collection"
    }

    data object ChangeArtwork : DetailMoreEntry {
        override val label = "Change artwork"
    }

    data class Open(val item: MediaItem) : DetailMoreEntry {
        override val label get() = "Go to ${item.title}"
    }
}

sealed interface DetailAction {
    data object Refresh : DetailAction
    data class SelectSeason(val seasonId: ItemId) : DetailAction
    data class SelectVersion(val version: VersionOption) : DetailAction
    data class SetRemembersVersion(val remembers: Boolean) : DetailAction
    data class SelectAudio(val streamIndex: Int) : DetailAction
    data class SelectSubtitle(val streamIndex: Int?) : DetailAction
}

class DetailViewModel(
    private val sourceId: SourceId,
    private val itemId: ItemId,
    private val capabilities: DeviceCapabilities,
    private val repository: LibraryRepository,
    private val trackChoices: TrackChoiceProvider,
    private val copies: TitleCopyFinder,
    private val onlineRatings: OnlineRatings,
) : ViewModel() {
    private val _state = MutableStateFlow(DetailState())
    private var load: Job? = null
    private var seasonLoad: Job? = null
    private val seasonCache = mutableMapOf<ItemId, List<MediaItem>>()
    private var copyEpisodes: List<MediaItem> = emptyList()

    val state: StateFlow<DetailState> = _state.asStateFlow()

    init {
        reload()
        viewModelScope.launch {
            repository.changes.collect {
                reload()
                refreshSimilar(it)
            }
        }
        viewModelScope.launch { repository.artworkServerChanges.collect { reload() } }
        viewModelScope.launch { followRatings() }
        viewModelScope.launch { offerArtworkChange(sourceId) }
    }

    fun onAction(action: DetailAction) {
        when (action) {
            DetailAction.Refresh -> reload()
            is DetailAction.SelectSeason -> selectSeason(action.seasonId)
            is DetailAction.SelectVersion -> selectVersion(action.version)
            is DetailAction.SetRemembersVersion -> setRemembersVersion(action.remembers)
            is DetailAction.SelectAudio -> updateSelection { it.copy(audioStreamIndex = action.streamIndex) }
            is DetailAction.SelectSubtitle -> selectSubtitle(action.streamIndex)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun followRatings() = state.filter { it.item != null }
        .distinctUntilChangedBy { it.item?.providerIds to it.series?.providerIds }
        .flatMapLatest { onlineRatings.ratings(it.item!!, it.series) }
        .collect { ratings -> _state.update { it.copy(ratings = ratings) } }

    private fun reload() {
        load?.cancel()
        load = viewModelScope.launch {
            try {
                val primary = repository.item(sourceId, itemId)
                _state.update { it.copy(item = primary, error = null, tracks = it.tracks ?: trackChoices.choices(primary, capabilities)) }
                coroutineScope {
                    val item = async { loadCopies(primary) }
                    when (primary.type) {
                        MediaItemType.Series -> launch { loadSeries(primary, item) }
                        MediaItemType.Episode -> launch { loadSeriesLink(primary) }
                        else -> Unit
                    }
                    if (primary.type != MediaItemType.Episode) launch { loadExtras(primary) }
                }
            } catch (e: AppException) {
                _state.update { it.copy(error = e.error) }
            }
        }
    }

    private suspend fun loadCopies(primary: MediaItem): MediaItem {
        val item = primary.withCopies(copies.copiesOf(primary))
        _state.update { it.copy(item = item, tracks = keptChoices(item, it.tracks)) }
        item.copies.forEach { offerArtworkChange(it.sourceId) }
        return item
    }

    private suspend fun offerArtworkChange(sourceId: SourceId) {
        if (repository.canChangeArtwork(sourceId)) _state.update { it.copy(canChangeArtwork = true) }
    }

    private suspend fun loadSeries(primary: MediaItem, withCopies: Deferred<MediaItem>) = coroutineScope {
        val copyEpisodes = async { copyEpisodesOf(withCopies.await()) }
        val copyNext = async { withCopies.await().copies.map { copy -> async { nextEpisodeOrNull(copy) } }.awaitAll() }
        val ownNext = async { runCatching { repository.nextEpisode(sourceId, primary.id) } }
        val isFirstLoad = _state.value.seasonId == null
        try {
            val seasons = repository.items(sourceId, primary.id, startIndex = 0).items.filter { it.type == MediaItemType.Season }
            val loads = seasons.associate { season -> season.id to async { orEmpty { episodes(season.id) } } }
            val next = ownNext.await()
            val opened = _state.value.seasonId ?: openingSeason(next.getOrNull(), seasons)
            _state.update { it.copy(seasons = seasons, seasonId = opened) }
            showEpisodes(opened?.let { id -> loads[id]?.await()?.ifEmpty { episodes(id) } }.orEmpty())
            if (next.isSuccess) showNext(next.getOrNull() ?: _state.value.episodes.firstOrNull())

            this@DetailViewModel.copyEpisodes = copyEpisodes.await()
            val furthest = furthest(copyNext.await() + next.getOrNull())
            loads.values.awaitAll()
            if (isFirstLoad && _state.value.seasonId == opened) _state.update { it.copy(seasonId = openingSeason(furthest, seasons)) }
            showEpisodes(_state.value.seasonId?.let(seasonCache::get).orEmpty())
            furthest?.let(::showNext)
        } catch (e: AppException) {
            _state.update { it.copy(error = e.error) }
        }
    }

    private fun showEpisodes(episodes: List<MediaItem>) = _state.update { it.copy(seasonItems = episodes.map(::withCopyEpisodes)) }

    private fun showNext(episode: MediaItem?) =
        _state.update { state -> state.copy(nextEpisode = episode?.let { state.episodes.sameEpisodeAs(it) ?: it }) }

    private suspend fun copyEpisodesOf(series: MediaItem): List<MediaItem> =
        series.copies.flatMap { orEmpty { repository.episodes(it.sourceId, it.id, seasonId = null) } }

    private fun furthest(episodes: List<MediaItem?>): MediaItem? =
        episodes.filterNotNull().maxWithOrNull(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber ?: 0 }))

    private suspend fun nextEpisodeOrNull(copy: MediaItem): MediaItem? = try {
        repository.nextEpisode(copy.sourceId, copy.id)
    } catch (_: AppException) {
        null
    }

    private fun openingSeason(next: MediaItem?, seasons: List<MediaItem>): ItemId? =
        next?.let { seasonOf(it, seasons) } ?: seasons.firstOrNull()?.id

    private fun seasonOf(episode: MediaItem, seasons: List<MediaItem>): ItemId? =
        episode.details.seasonId.takeIf { episode.sourceId == sourceId } ?: seasons.firstOrNull { it.episodeNumber == episode.seasonNumber }?.id

    private fun List<MediaItem>.sameEpisodeAs(episode: MediaItem): MediaItem? =
        firstOrNull { it.seasonNumber == episode.seasonNumber && it.episodeNumber == episode.episodeNumber }

    private suspend fun loadSeriesLink(episode: MediaItem) {
        val seriesId = episode.details.seriesId ?: return
        val series = try {
            repository.item(sourceId, seriesId)
        } catch (_: AppException) {
            _state.update { it.copy(ratings = it.ratings.copy(isLoading = false)) }
            return
        }
        _state.update { it.copy(series = series) }
    }

    private suspend fun loadExtras(item: MediaItem) = coroutineScope {
        val extras = async { orEmpty { repository.extras(sourceId, itemId) } }
        val collections = async { if (item.type == MediaItemType.Movie) orEmpty { repository.collectionsContaining(sourceId, itemId) } else emptyList() }
        val similar = async { _state.value.similar.ifEmpty { orEmpty { repository.similar(sourceId, itemId) } } }
        val (loadedExtras, loadedCollections, loadedSimilar) = awaitAll(extras, collections, similar)
        _state.update { it.copy(extras = loadedExtras, collections = loadedCollections, similar = it.similar.ifEmpty { loadedSimilar }) }
    }

    private suspend fun refreshSimilar(id: ItemId) {
        val stale = _state.value.similar.firstOrNull { it.id == id } ?: return
        val fresh = orEmpty { listOf(repository.item(stale.sourceId, id)) }.firstOrNull() ?: return
        _state.update { state -> state.copy(similar = state.similar.map { if (it.id == id) fresh else it }) }
    }

    private suspend fun orEmpty(load: suspend () -> List<MediaItem>): List<MediaItem> = try {
        load()
    } catch (e: AppException) {
        emptyList()
    }

    private suspend fun episodes(seasonId: ItemId): List<MediaItem> =
        repository.episodes(sourceId, itemId, seasonId).also { seasonCache[seasonId] = it }

    private fun withCopyEpisodes(episode: MediaItem): MediaItem {
        if (episode.episodeNumber == null) return episode
        return episode.withCopies(copyEpisodes.filter { it.seasonNumber == episode.seasonNumber && it.episodeNumber == episode.episodeNumber })
    }

    private fun selectSeason(seasonId: ItemId) {
        if (seasonId == _state.value.seasonId) return
        seasonCache[seasonId]?.let { cached ->
            _state.update { it.copy(seasonId = seasonId, seasonItems = cached.map(::withCopyEpisodes)) }
            return
        }
        seasonLoad?.cancel()
        seasonLoad = viewModelScope.launch {
            try {
                val items = episodes(seasonId).map(::withCopyEpisodes)
                _state.update { it.copy(seasonId = seasonId, seasonItems = items) }
            } catch (e: AppException) {
                _state.update { it.copy(error = e.error) }
            }
        }
    }

    private fun keptChoices(item: MediaItem, current: TrackChoices?): TrackChoices? {
        val fresh = trackChoices.choices(item, capabilities, current?.selectedVersion?.takeIf { current.isChosen })
        return if (current != null && fresh?.versions == current.versions) current.withSubtitleOf(fresh) else fresh
    }

    private fun TrackChoices.withSubtitleOf(fresh: TrackChoices): TrackChoices =
        if (fresh.selectedVersion != selectedVersion) this
        else copy(selection = selection.copy(subtitleStreamIndex = fresh.selection.subtitleStreamIndex))

    private fun selectSubtitle(streamIndex: Int?) {
        val item = _state.value.item ?: return
        val version = _state.value.tracks?.selectedVersion ?: return
        trackChoices.rememberSubtitle(item, version, streamIndex)
        updateSelection { it.copy(subtitleStreamIndex = streamIndex) }
    }

    private fun selectVersion(version: VersionOption) {
        val item = _state.value.item ?: return
        if (_state.value.tracks?.isRemembered == true) trackChoices.remember(item, version)
        _state.update { it.copy(tracks = trackChoices.choices(item, capabilities, version)) }
    }

    private fun setRemembersVersion(remembers: Boolean) {
        val item = _state.value.item ?: return
        val version = _state.value.tracks?.selectedVersion ?: return
        trackChoices.remember(item, version.takeIf { remembers })
        _state.update { it.copy(tracks = trackChoices.choices(item, capabilities, version)) }
    }

    private fun updateSelection(change: (TrackSelection) -> TrackSelection) {
        _state.update { state -> state.copy(tracks = state.tracks?.let { it.copy(selection = change(it.selection)) }) }
    }
}
