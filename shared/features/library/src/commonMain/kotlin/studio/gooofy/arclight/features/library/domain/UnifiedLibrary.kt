package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow

data class UnifiedLibrary(
    val mergesTitles: Boolean = true,
    val picksBestVersion: Boolean = true,
    val separatesLibraries: Boolean = false,
    val posters: Map<String, RowPoster> = emptyMap(),
)

interface UnifiedLibraryRepository {
    val settings: StateFlow<UnifiedLibrary>

    fun setMergesTitles(merges: Boolean)
    fun setPicksBestVersion(picks: Boolean)
    fun setSeparatesLibraries(separates: Boolean)
    fun setPoster(category: String, poster: RowPoster)
}
