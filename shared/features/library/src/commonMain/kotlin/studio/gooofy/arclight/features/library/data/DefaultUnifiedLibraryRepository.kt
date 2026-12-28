package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.library.domain.UnifiedLibrary
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository

class DefaultUnifiedLibraryRepository(private val store: PreferenceStore) : UnifiedLibraryRepository {
    private val _settings = MutableStateFlow(load())

    override val settings: StateFlow<UnifiedLibrary> = _settings.asStateFlow()

    override fun setMergesTitles(merges: Boolean) {
        store.putString(MERGES_TITLES_KEY, merges.toString())
        _settings.update { it.copy(mergesTitles = merges) }
    }

    override fun setPicksBestVersion(picks: Boolean) {
        store.putString(PICKS_BEST_VERSION_KEY, picks.toString())
        _settings.update { it.copy(picksBestVersion = picks) }
    }

    override fun setSeparatesLibraries(separates: Boolean) {
        store.putString(SEPARATES_LIBRARIES_KEY, separates.toString())
        _settings.update { it.copy(separatesLibraries = separates) }
    }

    override fun setPoster(category: String, poster: RowPoster) {
        val posters = _settings.value.posters + (category to poster)
        store.putString(POSTERS_KEY, Json.encodeToString(postersSerializer, posters))
        _settings.update { it.copy(posters = posters) }
    }

    fun reload() {
        _settings.value = load()
    }

    private fun load(): UnifiedLibrary {
        val defaults = UnifiedLibrary()
        return UnifiedLibrary(
            mergesTitles = store.flag(MERGES_TITLES_KEY) ?: defaults.mergesTitles,
            picksBestVersion = store.flag(PICKS_BEST_VERSION_KEY) ?: defaults.picksBestVersion,
            separatesLibraries = store.flag(SEPARATES_LIBRARIES_KEY) ?: defaults.separatesLibraries,
            posters = loadPosters() ?: defaults.posters,
        )
    }

    private fun loadPosters(): Map<String, RowPoster>? = try {
        store.getString(POSTERS_KEY)?.let { Json.decodeFromString(postersSerializer, it) }
    } catch (_: SerializationException) {
        null
    }

    private fun PreferenceStore.flag(key: String): Boolean? = getString(key)?.toBooleanStrictOrNull()

    companion object {
        private const val MERGES_TITLES_KEY = "unified_merges_titles"
        private const val PICKS_BEST_VERSION_KEY = "unified_picks_best_version"
        private const val SEPARATES_LIBRARIES_KEY = "library_separates_libraries"
        private const val POSTERS_KEY = "library_posters"
        private val postersSerializer = MapSerializer(String.serializer(), RowPoster.serializer())

        val SYNCED_KEYS = setOf(MERGES_TITLES_KEY, PICKS_BEST_VERSION_KEY, SEPARATES_LIBRARIES_KEY, POSTERS_KEY)
    }
}
