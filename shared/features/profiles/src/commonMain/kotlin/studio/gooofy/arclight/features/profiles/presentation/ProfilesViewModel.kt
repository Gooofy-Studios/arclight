package studio.gooofy.arclight.features.profiles.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.MAIN_PROFILE_ID
import studio.gooofy.arclight.features.profiles.domain.ProfileRepository

data class ProfilesState(
    val tiles: List<ProfileTile> = emptyList(),
    val active: ProfileTile? = null,
    val isPro: Boolean = false,
    val showsPicker: Boolean = false,
) {
    val hasProfiles: Boolean get() = isPro && tiles.size > 1
    val isKid: Boolean get() = hasProfiles && active?.isKid == true
    val canManage: Boolean get() = !isKid
    val isMainActive: Boolean get() = active == null || active.id == MAIN_PROFILE_ID
}

sealed interface ProfilesAction {
    data class Choose(val id: String) : ProfilesAction
    data class Unlocked(val id: String) : ProfilesAction
    data object ShowPicker : ProfilesAction
}

sealed interface ProfilesEffect {
    data class AskPin(val id: String) : ProfilesEffect
}

class ProfilesViewModel(private val repository: ProfileRepository, private val pro: ProAccess) : ViewModel() {
    private val _state = MutableStateFlow(ProfilesState())
    private val _effects = Channel<ProfilesEffect>(Channel.BUFFERED)
    private val wantsPicker = MutableStateFlow(true)

    val state: StateFlow<ProfilesState> = _state.asStateFlow()
    val effects: Flow<ProfilesEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(repository.profiles, repository.activeId, pro.isPro, wantsPicker) { profiles, activeId, isPro, wantsPicker ->
                if (!isPro && activeId != MAIN_PROFILE_ID) repository.select(MAIN_PROFILE_ID)
                if (profiles.size < 2) this@ProfilesViewModel.wantsPicker.value = false
                val tiles = profiles.map { it.tile }
                val state = ProfilesState(tiles, tiles.firstOrNull { it.id == activeId }, isPro)
                state.copy(showsPicker = wantsPicker && state.hasProfiles)
            }.collect { _state.value = it }
        }
    }

    fun onAction(action: ProfilesAction) {
        when (action) {
            is ProfilesAction.Choose -> choose(action.id)
            is ProfilesAction.Unlocked -> select(action.id)
            ProfilesAction.ShowPicker -> wantsPicker.value = true
        }
    }

    private fun choose(id: String) {
        val profile = repository.profile(id) ?: return
        if (profile.hasPin && id != repository.activeId.value) _effects.trySend(ProfilesEffect.AskPin(id)) else select(id)
    }

    private fun select(id: String) {
        repository.select(id)
        wantsPicker.update { false }
    }
}
