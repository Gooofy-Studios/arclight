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
) {
    val trailer: MediaItem? get() = extras.firstOrNull { it.details.extraKind == ExtraKind.Trailer }
    val extrasRow: List<MediaItem> get() = extras - setOfNotNull(trailer)

    val episodes: List<MediaItem> get() = seasonItems - seasonExtras.toSet()
    val seasonExtras: List<MediaItem>
        get() = if (seasonItems.any { it.episodeNumber != null }) seasonItems.filter { it.episodeNumber == null } else emptyList()

    val playTarget: MediaItem?
        get() = if (item?.type == MediaItemType.Series) nextEpisode else item

    val canRestart: Boolean get() = item?.type != MediaItemType.Series && playTarget?.isResumable == true

    fun start(fromBeginning: Boolean = false) = PlaybackStart(tracks?.selection, fromBeginning)

    val extraStart: PlaybackStart get() = PlaybackStart(isExtra = true)
}

sealed interface DetailAction {
    data object Refresh : DetailAction
    data object ToggleWatched : DetailAction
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

    val state: StateFlow<DetailState> = _state.asStateFlow()

    init {
        reload()
    }

    fun onAction(action: DetailAction) {
        when (action) {
            DetailAction.Refresh -> reload()
            DetailAction.ToggleWatched -> toggleWatched()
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
                if (item.type == MediaItemType.Series) loadSeries(item)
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
    }

    private suspend fun loadExtras(item: MediaItem) = coroutineScope {
        val extras = async { orEmpty { repository.extras(sourceId, itemId) } }
        val collections = async { if (item.type == MediaItemType.Movie) orEmpty { repository.collectionsContaining(sourceId, itemId) } else emptyList() }
        _state.update { it.copy(extras = extras.await(), collections = collections.await()) }
    }

    private suspend fun orEmpty(load: suspend () -> List<MediaItem>): List<MediaItem> = try {
        load()
    } catch (e: AppException) {
        emptyList()
    }

    private suspend fun episodes(seasonId: ItemId): List<MediaItem> = repository.episodes(sourceId, itemId, seasonId)

    private fun selectSeason(seasonId: ItemId) {
        if (seasonId == _state.value.seasonId) return
        _state.update { it.copy(seasonId = seasonId, seasonItems = emptyList()) }
        load?.cancel()
        load = viewModelScope.launch {
            try {
                _state.update { it.copy(seasonItems = episodes(seasonId)) }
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

    private fun toggleWatched() {
        val item = _state.value.item ?: return
        val played = !item.userData.played
        _state.update { it.copy(item = item.copy(userData = item.userData.copy(played = played, positionSeconds = 0.0))) }
        viewModelScope.launch {
            try {
                repository.setPlayed(sourceId, item.id, played)
            } catch (_: AppException) {
            }
            reload()
        }
    }
}
