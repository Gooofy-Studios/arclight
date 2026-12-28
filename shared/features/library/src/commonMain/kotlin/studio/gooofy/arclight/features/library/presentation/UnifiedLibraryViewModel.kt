package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.features.library.domain.UnifiedLibrary
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository

data class ArtworkServerOption(val sourceId: String?, val name: String, val isSelected: Boolean)

fun UnifiedLibrary.artworkServerOptions(servers: List<ServerSection>): List<ArtworkServerOption> {
    if (!mergesTitles || servers.size < 2) return emptyList()
    val chosen = artworkServer?.takeIf { id -> servers.any { it.sourceId.value == id } }
    return listOf(ArtworkServerOption(null, AUTOMATIC, chosen == null)) + servers.map { ArtworkServerOption(it.sourceId.value, it.name, it.sourceId.value == chosen) }
}

private const val AUTOMATIC = "Automatic"

sealed interface UnifiedLibraryAction {
    data class SetMergesTitles(val merges: Boolean) : UnifiedLibraryAction
    data class SetPicksBestVersion(val picks: Boolean) : UnifiedLibraryAction
    data class SetSeparatesLibraries(val separates: Boolean) : UnifiedLibraryAction
    data class SetArtworkServer(val sourceId: String?) : UnifiedLibraryAction
}

class UnifiedLibraryViewModel(private val repository: UnifiedLibraryRepository) : ViewModel() {
    val state: StateFlow<UnifiedLibrary> = repository.settings

    fun onAction(action: UnifiedLibraryAction) {
        when (action) {
            is UnifiedLibraryAction.SetMergesTitles -> repository.setMergesTitles(action.merges)
            is UnifiedLibraryAction.SetPicksBestVersion -> repository.setPicksBestVersion(action.picks)
            is UnifiedLibraryAction.SetSeparatesLibraries -> repository.setSeparatesLibraries(action.separates)
            is UnifiedLibraryAction.SetArtworkServer -> repository.setArtworkServer(action.sourceId)
        }
    }
}
