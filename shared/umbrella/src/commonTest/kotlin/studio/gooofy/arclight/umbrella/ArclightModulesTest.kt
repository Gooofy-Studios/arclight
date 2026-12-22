package studio.gooofy.arclight.umbrella

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.koin.dsl.koinApplication
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.core.storage.SyncedPreferenceStore
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.InMemorySecureStore
import studio.gooofy.arclight.features.cast.domain.AdvertisedDevice
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork
import kotlin.test.Test
import kotlin.test.assertTrue

private object NoNearbyNetwork : NearbyNetwork {
    override fun advertise(device: AdvertisedDevice) = AutoCloseable {}

    override fun browse(): Flow<List<NearbyDevice>> = emptyFlow()
}

class ArclightModulesTest {
    private val koin = koinApplication {
        modules(arclightModules(ClientInfo("Arclight", "1", "Test", "en"), ::InMemorySecureStore, ::InMemoryPreferenceStore, null, null, { NoNearbyNetwork }, ""))
    }.koin

    @Test
    fun everyFeaturesSettingsSync() {
        val keys = koin.getAll<SyncedSettings>().flatMap { it.keys }

        assertTrue("appearance_theme" in keys)
        assertTrue("playback_watched_percent" in keys)
    }

    @Test
    fun preferenceWritesGoThroughSync() {
        koin.get<PreferenceStore>().putString("playback_watched_percent", "80")

        assertTrue(koin.get<SyncedPreferenceStore>().edits.edits.value.isNotEmpty())
    }
}
