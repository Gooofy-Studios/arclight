package studio.gooofy.arclight.features.cast.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import studio.gooofy.arclight.features.cast.data.ArclightDevices
import studio.gooofy.arclight.features.cast.domain.NearbyDevice

data class NearbyDevices(val devices: List<NearbyDevice> = emptyList())

class CastDevicesViewModel internal constructor(devices: ArclightDevices) : ViewModel() {
    val state: StateFlow<NearbyDevices> = devices.nearby()
        .map(::NearbyDevices)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NearbyDevices())
}

private const val STOP_TIMEOUT_MILLIS = 5_000L
