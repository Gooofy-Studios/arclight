package studio.gooofy.arclight.features.playback.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.features.playback.domain.DolbyVisionChoice
import studio.gooofy.arclight.features.playback.domain.PlaybackPlanner
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.domain.prefersHdr10

sealed interface MediaInfoState {
    data object Loading : MediaInfoState
    data class Ready(val info: MediaInfo) : MediaInfoState
    data class Failed(val error: AppError) : MediaInfoState
}

sealed interface MediaInfoAction {
    data class SelectDolbyVision(val choice: DolbyVisionChoice) : MediaInfoAction
}

class MediaInfoViewModel(
    private val sourceId: SourceId,
    private val itemId: ItemId,
    private val versionId: VersionId?,
    private val capabilities: DeviceCapabilities,
    private val repository: PlaybackRepository,
    private val planner: PlaybackPlanner,
    private val preferences: PlaybackPreferences,
) : ViewModel() {
    private val _state = MutableStateFlow<MediaInfoState>(MediaInfoState.Loading)
    private var item: MediaItem? = null

    val state: StateFlow<MediaInfoState> = _state.asStateFlow()
    val dolbyVisionChoices: List<DolbyVisionChoice> = DolbyVisionChoice.entries

    init {
        viewModelScope.launch {
            try {
                item = repository.item(sourceId, itemId)
                refresh()
            } catch (e: AppException) {
                _state.value = MediaInfoState.Failed(e.error)
            }
        }
    }

    fun onAction(action: MediaInfoAction) {
        when (action) {
            is MediaInfoAction.SelectDolbyVision -> {
                preferences.setDolbyVisionChoice(sourceId, itemId, action.choice)
                refresh()
            }
        }
    }

    private fun refresh() {
        val item = item ?: return
        val version = item.versions.firstOrNull { it.id == versionId } ?: planner.bestVersion(item, capabilities) ?: return
        val plan = planner.plan(item, version, emptyMap(), capabilities, prefersHdr10 = preferences.prefersHdr10(sourceId, itemId))
        _state.value = MediaInfoState.Ready(mediaInfo(plan, capabilities, choice(version)))
    }

    private fun choice(version: MediaVersion): DolbyVisionChoice? =
        preferences.dolbyVisionChoice(sourceId, itemId).takeIf { planner.convertsDolbyVision(version, capabilities) }
}
