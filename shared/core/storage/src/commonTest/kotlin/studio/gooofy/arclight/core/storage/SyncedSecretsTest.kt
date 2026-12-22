package studio.gooofy.arclight.core.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SyncedSecretsTest {
    private val store = object : SecureStore {
        val values = mutableMapOf<String, String>()

        override fun getString(key: String): String? = values[key]

        override fun putString(key: String, value: String) {
            values[key] = value
        }

        override fun remove(key: String) {
            values.remove(key)
        }
    }
    private val edits = mutableListOf<String>()
    private val secrets = SyncedSecrets(store) { _, key -> edits += key }

    @Test
    fun valuesAreKeptPerProfileAndAnnounced() {
        secrets.put("main", "trakt", "a")
        secrets.put("kid", "trakt", "b")

        assertEquals("a", SyncedSecrets(store).get("main", "trakt"))
        assertEquals("b", SyncedSecrets(store).get("kid", "trakt"))
        assertEquals(listOf("main/trakt", "kid/trakt"), edits)
    }

    @Test
    fun whatArrivesBySyncIsNotAnnouncedAgain() {
        secrets.putSynced("main/trakt", "a")
        secrets.removeSynced("main/trakt")

        assertEquals(emptyList(), edits)
    }

    @Test
    fun removingAProfileRemovesOnlyItsSecrets() {
        secrets.put("main", "trakt", "a")
        secrets.put("kid", "trakt", "b")
        secrets.put("kid", "trakt_merged", "c")

        secrets.removeProfile("kid")

        assertNull(secrets.get("kid", "trakt"))
        assertEquals(setOf("main/trakt"), secrets.values.value.keys)
    }
}
