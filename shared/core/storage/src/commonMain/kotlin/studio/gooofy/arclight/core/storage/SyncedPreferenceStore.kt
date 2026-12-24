package studio.gooofy.arclight.core.storage

import studio.gooofy.arclight.core.model.MAIN_PROFILE_ID
import studio.gooofy.arclight.core.model.SyncGroup

class SyncedSettings(val keys: Set<String>, val group: SyncGroup, val isPerProfile: Boolean = false, val reload: () -> Unit)

class SyncedPreferenceStore(
    private val store: PreferenceStore,
    private val syncedKeys: () -> Set<String>,
    private val profileKeys: () -> Set<String> = { emptySet() },
    private val activeProfile: () -> String = { MAIN_PROFILE_ID },
) : PreferenceStore {
    val edits = PendingEdits(store)

    override fun getString(key: String): String? = store.getString(scoped(key))

    override fun putString(key: String, value: String) {
        val stored = scoped(key)
        store.putString(stored, value)
        if (key in syncedKeys()) edits.edited(COLLECTION, stored)
    }

    fun getSynced(key: String): String? = store.getString(key)

    fun putSynced(key: String, value: String) = store.putString(key, value)

    private fun scoped(key: String): String {
        val profile = activeProfile()
        return if (profile != MAIN_PROFILE_ID && key in profileKeys()) profileKey(profile, key) else key
    }

    companion object {
        const val COLLECTION = "settings"
        private const val PROFILE_PREFIX = "profile."

        fun profileKey(profileId: String, key: String): String = "$PROFILE_PREFIX$profileId.$key"

        fun baseKey(key: String): String =
            if (key.startsWith(PROFILE_PREFIX)) key.removePrefix(PROFILE_PREFIX).substringAfter('.') else key
    }
}
