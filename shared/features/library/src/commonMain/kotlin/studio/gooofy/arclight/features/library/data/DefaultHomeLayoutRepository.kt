package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeRowSetting

class DefaultHomeLayoutRepository(private val store: PreferenceStore) : HomeLayoutRepository {
    private val _saved = MutableStateFlow(load())

    override val saved: StateFlow<List<HomeRowSetting>?> = _saved.asStateFlow()

    override fun save(rows: List<HomeRowSetting>) {
        store.putString(LAYOUT_KEY, json.encodeToString(serializer, rows))
        _saved.value = rows
    }

    fun reload() {
        _saved.value = load()
    }

    private fun load(): List<HomeRowSetting>? = try {
        store.getString(LAYOUT_KEY)?.let { json.decodeFromString(serializer, it) }
    } catch (_: SerializationException) {
        null
    }

    companion object {
        private const val LAYOUT_KEY = "home_layout"
        private val serializer = ListSerializer(HomeRowSetting.serializer())
        private val json = Json { ignoreUnknownKeys = true }

        val SYNCED_KEYS = setOf(LAYOUT_KEY)
    }
}
