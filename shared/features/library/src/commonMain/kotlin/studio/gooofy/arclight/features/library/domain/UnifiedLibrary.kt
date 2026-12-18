package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow

data class UnifiedLibrary(
    val mergesTitles: Boolean = true,
    val picksBestVersion: Boolean = true,
)

interface UnifiedLibraryRepository {
    val settings: StateFlow<UnifiedLibrary>

    fun setMergesTitles(merges: Boolean)
    fun setPicksBestVersion(picks: Boolean)
}
