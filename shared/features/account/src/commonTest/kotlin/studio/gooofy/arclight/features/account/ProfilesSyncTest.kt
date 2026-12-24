package studio.gooofy.arclight.features.account

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.storage.SyncedPreferenceStore
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.features.account.data.ProfilesSyncCollection
import studio.gooofy.arclight.features.account.data.SettingsSyncCollection
import studio.gooofy.arclight.features.account.domain.Exported
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ProfilesSyncTest {
    private val sam = Profile("sam", "Sam", avatar = 2)

    @Test
    fun profilesTravelBetweenDevices() = runTest {
        val other = TestSources().apply { profiles.save(sam) }
        val here = TestSources()
        val exported = ProfilesSyncCollection(other.profiles, other.activeProfile).export(sam.id)

        val collection = ProfilesSyncCollection(here.profiles, here.activeProfile)
        collection.apply(sam.id, assertIs<Exported.Present>(exported).value)

        assertEquals(sam, here.profiles.profile(sam.id))
        assertEquals(listOf(sam.id), collection.localKeys())
    }

    @Test
    fun aProfileRemovedElsewhereFallsBackToTheMainOne() = runTest {
        val here = TestSources().apply { profiles.save(sam) }
        here.activeProfile.select(sam.id)

        ProfilesSyncCollection(here.profiles, here.activeProfile).apply(sam.id, null)

        assertEquals(Profile.Main, here.profiles.active)
    }

    @Test
    fun eachProfilesSettingsAreShared() = runTest {
        val sources = TestSources().apply { profiles.save(sam) }
        var reloads = 0
        val settings = listOf(SyncedSettings(setOf("audio"), SyncGroup.Playback, isPerProfile = true) { reloads++ }, SyncedSettings(setOf("theme"), SyncGroup.Appearance) {})
        val store = SyncedPreferenceStore(InMemoryPreferenceStore(), { setOf("audio", "theme") }, { setOf("audio") }, { sources.profiles.active.id })
        val collection = SettingsSyncCollection(store, sources.profiles) { settings }
        val samAudio = SyncedPreferenceStore.profileKey(sam.id, "audio")

        collection.apply(samAudio, "fr")
        store.putString("theme", "storm")

        assertEquals(1, reloads)
        assertEquals(setOf("theme", samAudio), collection.localKeys().toSet())
        sources.activeProfile.select(sam.id)
        assertEquals("fr", store.getString("audio"))
    }
}
