package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.library.domain.ArtworkPick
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

    override fun setArtworkPicks(picks: Map<String, ArtworkPick>) {
        store.putString(ARTWORK_PICKS_KEY, Json.encodeToString(artworkPicksSerializer, picks))
        _settings.update { it.copy(artworkPicks = picks) }
    }

    override fun setArtworkServer(sourceId: String?) {
        store.putString(ARTWORK_SERVER_KEY, sourceId.orEmpty())
        _settings.update { it.copy(artworkServer = sourceId) }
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
            posters = store.map(POSTERS_KEY, postersSerializer) ?: defaults.posters,
            artworkPicks = store.map(ARTWORK_PICKS_KEY, artworkPicksSerializer) ?: defaults.artworkPicks,
            artworkServer = store.getString(ARTWORK_SERVER_KEY)?.ifEmpty { null },
        )
    }

    private fun <T> PreferenceStore.map(key: String, serializer: KSerializer<Map<String, T>>): Map<String, T>? = try {
        getString(key)?.let { Json.decodeFromString(serializer, it) }
    } catch (_: SerializationException) {
        null
    }

    private fun PreferenceStore.flag(key: String): Boolean? = getString(key)?.toBooleanStrictOrNull()

    companion object {
        private const val MERGES_TITLES_KEY = "unified_merges_titles"
        private const val PICKS_BEST_VERSION_KEY = "unified_picks_best_version"
        private const val SEPARATES_LIBRARIES_KEY = "library_separates_libraries"
        private const val POSTERS_KEY = "library_posters"
        private const val ARTWORK_PICKS_KEY = "library_artwork_picks"
        private const val ARTWORK_SERVER_KEY = "library_artwork_server"
        private val postersSerializer = MapSerializer(String.serializer(), RowPoster.serializer())
        private val artworkPicksSerializer = MapSerializer(String.serializer(), ArtworkPick.serializer())

        val SYNCED_KEYS = setOf(MERGES_TITLES_KEY, PICKS_BEST_VERSION_KEY, SEPARATES_LIBRARIES_KEY, POSTERS_KEY, ARTWORK_PICKS_KEY, ARTWORK_SERVER_KEY)
    }
}
