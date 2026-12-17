package studio.gooofy.arclight.features.cast.domain

import kotlinx.coroutines.flow.Flow

data class NearbyDevice(val id: String, val name: String, val host: String, val port: Int)

data class AdvertisedDevice(val id: String, val name: String, val port: Int)

interface NearbyNetwork {
    fun advertise(device: AdvertisedDevice): AutoCloseable

    fun browse(): Flow<List<NearbyDevice>>
}
