package studio.gooofy.arclight.features.pro.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import studio.gooofy.arclight.features.pro.domain.ProRepository
import studio.gooofy.arclight.features.pro.domain.ProStatus

data class ProState(val isAvailable: Boolean, val status: ProStatus, val hasIntroOffer: Boolean) {
    val isPro: Boolean get() = !isAvailable || status.isActive

    fun canAddServer(serverCount: Int): Boolean = serverCount == 0 || isPro
}

sealed interface ProAction {
    data object IntroOfferShown : ProAction
}

class ProViewModel(private val repository: ProRepository) : ViewModel() {
    val state: StateFlow<ProState> = combine(repository.status, repository.hasIntroOffer) { status, hasIntroOffer ->
        ProState(repository.isAvailable, status, hasIntroOffer)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProState(repository.isAvailable, repository.status.value, repository.hasIntroOffer.value))

    fun onAction(action: ProAction) {
        when (action) {
            ProAction.IntroOfferShown -> repository.introOfferShown()
        }
    }
}
