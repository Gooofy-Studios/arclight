package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

data class UnifiedLibrary(
    val mergesTitles: Boolean = true,
    val picksBestVersion: Boolean = true,
    val separatesLibraries: Boolean = false,
    val posters: Map<String, RowPoster> = emptyMap(),
    val artworkPicks: Map<String, ArtworkPick> = emptyMap(),
    val artworkServer: String? = null,
)

@Serializable
data class ArtworkPick(val sourceId: String, val path: String, val largePath: String)

interface UnifiedLibraryRepository {
    val settings: StateFlow<UnifiedLibrary>

    fun setMergesTitles(merges: Boolean)
    fun setPicksBestVersion(picks: Boolean)
    fun setSeparatesLibraries(separates: Boolean)
    fun setPoster(category: String, poster: RowPoster)
    fun setArtworkPicks(picks: Map<String, ArtworkPick>)
    fun setArtworkServer(sourceId: String?)
}
