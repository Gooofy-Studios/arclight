package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class SyncedSecrets(private val secureStore: SecureStore, private val edits: SyncEdits = SyncEdits.None) {
    private val _values = MutableStateFlow(load())

    val values: StateFlow<Map<String, String>> = _values.asStateFlow()

    fun get(profileId: String, name: String): String? = _values.value[key(profileId, name)]

    fun put(profileId: String, name: String, value: String) {
        val key = key(profileId, name)
        putSynced(key, value)
        edits.edited(COLLECTION, key)
    }

    fun remove(profileId: String, name: String) {
        val key = key(profileId, name)
        if (key !in _values.value) return
        removeSynced(key)
        edits.edited(COLLECTION, key)
    }

    fun removeProfile(profileId: String) =
        _values.value.keys.filter { it.startsWith("$profileId/") }.forEach { remove(profileId, it.substringAfter('/')) }

    fun putSynced(key: String, value: String) = persist { it + (key to value) }

    fun removeSynced(key: String) = persist { it - key }

    private fun persist(change: (Map<String, String>) -> Map<String, String>) {
        val changed = change(_values.value)
        secureStore.putString(KEY, Json.encodeToString(serializer, changed))
        _values.value = changed
    }

    private fun load(): Map<String, String> = secureStore.getString(KEY)?.let { Json.decodeFromString(serializer, it) }.orEmpty()

    companion object {
        const val COLLECTION = "secrets"
        private const val KEY = "synced_secrets"
        private val serializer = MapSerializer(String.serializer(), String.serializer())

        fun key(profileId: String, name: String): String = "$profileId/$name"
    }
}
