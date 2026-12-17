package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.library.domain.HiddenItem
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeRowSetting

class DefaultHomeLayoutRepository(private val store: PreferenceStore) : HomeLayoutRepository {
    private val _saved = MutableStateFlow(loadLayout())
    private val _hidden = MutableStateFlow(loadHidden())

    override val saved: StateFlow<List<HomeRowSetting>?> = _saved.asStateFlow()
    override val hidden: StateFlow<Set<HiddenItem>> = _hidden.asStateFlow()

    override fun save(rows: List<HomeRowSetting>) {
        store.putString(LAYOUT_KEY, json.encodeToString(ListSerializer(HomeRowSetting.serializer()), rows))
        _saved.value = rows
    }

    override fun setHidden(item: HiddenItem, isHidden: Boolean) {
        val items = if (isHidden) _hidden.value + item else _hidden.value - item
        store.putString(HIDDEN_KEY, json.encodeToString(ListSerializer(HiddenItem.serializer()), items.toList()))
        _hidden.value = items
    }

    fun reload() {
        _saved.value = loadLayout()
        _hidden.value = loadHidden()
    }

    private fun loadLayout(): List<HomeRowSetting>? = store.getString(LAYOUT_KEY)?.let { decodeKnown(it, HomeRowSetting.serializer()) }

    private fun loadHidden(): Set<HiddenItem> = store.getString(HIDDEN_KEY)?.let { decodeKnown(it, HiddenItem.serializer()) }.orEmpty().toSet()

    private fun <T> decodeKnown(value: String, serializer: KSerializer<T>): List<T>? = try {
        json.decodeFromString(JsonArray.serializer(), value).mapNotNull { element ->
            try {
                json.decodeFromJsonElement(serializer, element)
            } catch (_: SerializationException) {
                null
            }
        }
    } catch (_: SerializationException) {
        null
    }

    companion object {
        private const val LAYOUT_KEY = "home_layout"
        private const val HIDDEN_KEY = "home_hidden_items"
        private val json = Json { ignoreUnknownKeys = true }

        val SYNCED_KEYS = setOf(LAYOUT_KEY, HIDDEN_KEY)
    }
}
