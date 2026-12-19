package studio.gooofy.arclight.features.pro.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import studio.gooofy.arclight.features.pro.domain.ProRepository
import studio.gooofy.arclight.features.pro.domain.ProStatus

data class ProState(val isAvailable: Boolean, val status: ProStatus) {
    val isPro: Boolean get() = !isAvailable || status.isActive

    fun canAddServer(serverCount: Int): Boolean = serverCount == 0 || isPro
}

class ProViewModel(private val repository: ProRepository) : ViewModel() {
    val state: StateFlow<ProState> = repository.status
        .map { ProState(repository.isAvailable, it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProState(repository.isAvailable, repository.status.value))
}
