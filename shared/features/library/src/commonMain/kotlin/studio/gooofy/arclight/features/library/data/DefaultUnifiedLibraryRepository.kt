package studio.gooofy.arclight.features.library.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.gooofy.arclight.core.storage.PreferenceStore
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

    fun reload() {
        _settings.value = load()
    }

    private fun load(): UnifiedLibrary {
        val defaults = UnifiedLibrary()
        return UnifiedLibrary(
            mergesTitles = store.flag(MERGES_TITLES_KEY) ?: defaults.mergesTitles,
            picksBestVersion = store.flag(PICKS_BEST_VERSION_KEY) ?: defaults.picksBestVersion,
        )
    }

    private fun PreferenceStore.flag(key: String): Boolean? = getString(key)?.toBooleanStrictOrNull()

    companion object {
        private const val MERGES_TITLES_KEY = "unified_merges_titles"
        private const val PICKS_BEST_VERSION_KEY = "unified_picks_best_version"

        val SYNCED_KEYS = setOf(MERGES_TITLES_KEY, PICKS_BEST_VERSION_KEY)
    }
}
