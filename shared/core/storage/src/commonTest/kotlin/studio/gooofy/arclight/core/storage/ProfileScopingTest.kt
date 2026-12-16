package studio.gooofy.arclight.core.storage

import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.core.model.MAIN_PROFILE_ID
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileScopingTest {
    private val sources = TestSources()
    private val kids = Profile("kids", "Kids", isKid = true, maxRating = ContentRating.PG)

    @Test
    fun sessionsBelongToTheActiveProfile() {
        sources.profiles.save(kids)
        sources.sessionStore.save(testSession(id = "home"))
        sources.sessionStore.save(testSession(id = "home-kids").copy(profileId = kids.id))

        assertEquals(listOf("home"), sources.sessionStore.sessions.value.map { it.sourceId.value })

        sources.activeProfile.select(kids.id)

        val session = sources.sessionStore.sessions.value.single()
        assertEquals("home-kids", session.sourceId.value)
        assertEquals(ContentRating.PG, session.maxRating)
    }

    @Test
    fun aDeletedActiveProfileFallsBackToTheMainOne() {
        sources.profiles.save(kids)
        sources.activeProfile.select(kids.id)

        sources.profiles.remove(kids.id)
        sources.activeProfile.refresh()

        assertEquals(MAIN_PROFILE_ID, sources.profiles.active.id)
    }

    @Test
    fun theMainProfileAlwaysExists() {
        sources.profiles.remove(MAIN_PROFILE_ID)

        assertEquals(listOf(MAIN_PROFILE_ID), sources.profiles.profiles.value.map { it.id })
    }

    @Test
    fun profileSettingsAreKeptApart() {
        var active = MAIN_PROFILE_ID
        val raw = InMemoryPreferenceStore()
        val store = SyncedPreferenceStore(raw, syncedKeys = { setOf("audio", "theme") }, profileKeys = { setOf("audio") }, activeProfile = { active })

        store.putString("audio", "en")
        store.putString("theme", "storm")
        active = kids.id
        store.putString("audio", "fr")

        assertEquals("fr", store.getString("audio"))
        assertEquals("storm", store.getString("theme"))
        active = MAIN_PROFILE_ID
        assertEquals("en", store.getString("audio"))
        val kidsKey = SyncedPreferenceStore.profileKey(kids.id, "audio")
        assertEquals("fr", raw.getString(kidsKey))
        assertEquals("audio", SyncedPreferenceStore.baseKey(kidsKey))
        assertEquals(setOf("audio", "theme", kidsKey), store.edits.edits.value.keys.map { it.key }.toSet())
    }

    @Test
    fun otherProfilesSignInAsTheirOwnDevice() {
        sources.profiles.save(kids)

        assertEquals(sources.sessionStore.deviceId, sources.sessionStore.deviceId(MAIN_PROFILE_ID))
        assertEquals("${sources.sessionStore.deviceId}-kids", sources.sessionStore.deviceId(kids.id))
        assertNull(sources.sessionStore.sessions.value.firstOrNull())
    }
}
