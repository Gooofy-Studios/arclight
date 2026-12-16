package studio.gooofy.arclight.core.storage

class SyncedSettings(val keys: Set<String>, val reload: () -> Unit)

class SyncedPreferenceStore(
    private val store: PreferenceStore,
    private val syncedKeys: () -> Set<String>,
) : PreferenceStore {
    val edits = PendingEdits(store)

    override fun getString(key: String): String? = store.getString(key)

    override fun putString(key: String, value: String) {
        store.putString(key, value)
        if (key in syncedKeys()) edits.edited(COLLECTION, key)
    }

    fun putSynced(key: String, value: String) = store.putString(key, value)

    companion object {
        const val COLLECTION = "settings"
    }
}
