package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ExtraKind
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackChoiceProvider
import studio.gooofy.arclight.core.player.TrackChoices
import studio.gooofy.arclight.core.player.TrackSelection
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
) {
    val trailer: MediaItem? get() = extras.firstOrNull { it.details.extraKind == ExtraKind.Trailer }
    val extrasRow: List<MediaItem> get() = extras - setOfNotNull(trailer)
    val remoteTrailerUrl: String? get() = item?.details?.remoteTrailerUrl?.takeIf { trailer == null }
    val remoteTrailerVideoId: String? get() = remoteTrailerUrl?.let(::youTubeVideoId)

    val moreEntries: List<DetailMoreEntry>
        get() = listOfNotNull(DetailMoreEntry.AddToCollection.takeIf { item?.type == MediaItemType.Movie }) +
            (listOfNotNull(series) + collections).map(DetailMoreEntry::Open)

    val episodes: List<MediaItem> get() = seasonItems - seasonExtras.toSet()
    val seasonExtras: List<MediaItem>
        get() = if (seasonItems.any { it.episodeNumber != null }) seasonItems.filter { it.episodeNumber == null } else emptyList()

    val playTarget: MediaItem?
        get() = if (item?.type == MediaItemType.Series) nextEpisode else item

    val canRestart: Boolean get() = playTarget?.isResumable == true

    fun start(fromBeginning: Boolean = false) = PlaybackStart(tracks?.selection, fromBeginning)

    val extraStart: PlaybackStart get() = PlaybackStart(isExtra = true)
}

sealed interface DetailMoreEntry {
    val label: String

    data object AddToCollection : DetailMoreEntry {
        override val label = "Add to collection"
    }

    data class Open(val item: MediaItem) : DetailMoreEntry {
        override val label get() = "Go to ${item.title}"
    }
}

sealed interface DetailAction {
    data object Refresh : DetailAction
    data class SelectSeason(val seasonId: ItemId) : DetailAction
    data class SelectVersion(val versionId: VersionId) : DetailAction
    data class SelectAudio(val streamIndex: Int) : DetailAction
    data class SelectSubtitle(val streamIndex: Int?) : DetailAction
}

class DetailViewModel(
    private val sourceId: SourceId,
    private val itemId: ItemId,
    private val capabilities: DeviceCapabilities,
    private val repository: LibraryRepository,
    private val trackChoices: TrackChoiceProvider,
) : ViewModel() {
    private val _state = MutableStateFlow(DetailState())
    private var load: Job? = null
    private val seasonCache = mutableMapOf<ItemId, List<MediaItem>>()

    val state: StateFlow<DetailState> = _state.asStateFlow()

    init {
        reload()
        viewModelScope.launch { repository.changes.collect { reload() } }
    }

    fun onAction(action: DetailAction) {
        when (action) {
            DetailAction.Refresh -> reload()
            is DetailAction.SelectSeason -> selectSeason(action.seasonId)
            is DetailAction.SelectVersion -> selectVersion(action.versionId)
            is DetailAction.SelectAudio -> updateSelection { it.copy(audioStreamIndex = action.streamIndex) }
            is DetailAction.SelectSubtitle -> updateSelection { it.copy(subtitleStreamIndex = action.streamIndex) }
        }
    }

    private fun reload() {
        load?.cancel()
        load = viewModelScope.launch {
            try {
                val item = repository.item(sourceId, itemId)
                _state.update { it.copy(item = item, error = null, tracks = it.tracks ?: trackChoices.choices(item, capabilities)) }
                when (item.type) {
                    MediaItemType.Series -> loadSeries(item)
                    MediaItemType.Episode -> loadSeriesLink(item)
                    else -> Unit
                }
                if (item.type != MediaItemType.Episode) loadExtras(item)
            } catch (e: AppException) {
                _state.update { it.copy(error = e.error) }
            }
        }
    }

    private suspend fun loadSeries(series: MediaItem) {
        val seasons = repository.items(sourceId, series.id, startIndex = 0).items.filter { it.type == MediaItemType.Season }
        val nextEpisode = repository.nextEpisode(sourceId, series.id)
        val seasonId = _state.value.seasonId ?: nextEpisode?.details?.seasonId ?: seasons.firstOrNull()?.id
        val seasonItems = seasonId?.let { episodes(it) }.orEmpty()
        _state.update { it.copy(seasons = seasons, seasonId = seasonId, seasonItems = seasonItems) }
        _state.update { it.copy(nextEpisode = nextEpisode ?: it.episodes.firstOrNull()) }
        prefetch(seasons.map { it.id } - setOfNotNull(seasonId))
    }

    private fun prefetch(seasonIds: List<ItemId>) {
        seasonIds.forEach { viewModelScope.launch { orEmpty { episodes(it) } } }
    }

    private suspend fun loadSeriesLink(episode: MediaItem) {
        val seriesId = episode.details.seriesId ?: return
        val series = try {
            repository.item(sourceId, seriesId)
        } catch (_: AppException) {
            return
        }
        _state.update { it.copy(series = series) }
    }

    private suspend fun loadExtras(item: MediaItem) = coroutineScope {
        val extras = async { orEmpty { repository.extras(sourceId, itemId) } }
        val collections = async { if (item.type == MediaItemType.Movie) orEmpty { repository.collectionsContaining(sourceId, itemId) } else emptyList() }
        val similar = async { orEmpty { repository.similar(sourceId, itemId) } }
        _state.update { it.copy(extras = extras.await(), collections = collections.await(), similar = similar.await()) }
    }

    private suspend fun orEmpty(load: suspend () -> List<MediaItem>): List<MediaItem> = try {
        load()
    } catch (e: AppException) {
        emptyList()
    }

    private suspend fun episodes(seasonId: ItemId): List<MediaItem> =
        repository.episodes(sourceId, itemId, seasonId).also { seasonCache[seasonId] = it }

    private fun selectSeason(seasonId: ItemId) {
        if (seasonId == _state.value.seasonId) return
        seasonCache[seasonId]?.let { cached ->
            _state.update { it.copy(seasonId = seasonId, seasonItems = cached) }
            return
        }
        load?.cancel()
        load = viewModelScope.launch {
            try {
                val items = episodes(seasonId)
                _state.update { it.copy(seasonId = seasonId, seasonItems = items) }
            } catch (e: AppException) {
                _state.update { it.copy(error = e.error) }
            }
        }
    }

    private fun selectVersion(versionId: VersionId) {
        val item = _state.value.item ?: return
        _state.update { it.copy(tracks = trackChoices.choices(item, capabilities, versionId)) }
    }

    private fun updateSelection(change: (TrackSelection) -> TrackSelection) {
        _state.update { state -> state.copy(tracks = state.tracks?.let { it.copy(selection = change(it.selection)) }) }
    }
}
