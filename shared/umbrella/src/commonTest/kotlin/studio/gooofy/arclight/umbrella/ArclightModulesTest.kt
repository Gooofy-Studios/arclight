package studio.gooofy.arclight.umbrella

import org.koin.dsl.koinApplication
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.core.storage.SyncedPreferenceStore
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.InMemorySecureStore
import kotlin.test.Test
import kotlin.test.assertTrue

class ArclightModulesTest {
    private val koin = koinApplication {
        modules(arclightModules(ClientInfo("Arclight", "1", "Test", "en"), ::InMemorySecureStore, ::InMemoryPreferenceStore, null, null))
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
