package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.features.library.domain.UnifiedLibrary
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository

sealed interface UnifiedLibraryAction {
    data class SetMergesTitles(val merges: Boolean) : UnifiedLibraryAction
    data class SetPicksBestVersion(val picks: Boolean) : UnifiedLibraryAction
    data class SetSeparatesLibraries(val separates: Boolean) : UnifiedLibraryAction
}

class UnifiedLibraryViewModel(private val repository: UnifiedLibraryRepository) : ViewModel() {
    val state: StateFlow<UnifiedLibrary> = repository.settings

    fun onAction(action: UnifiedLibraryAction) {
        when (action) {
            is UnifiedLibraryAction.SetMergesTitles -> repository.setMergesTitles(action.merges)
            is UnifiedLibraryAction.SetPicksBestVersion -> repository.setPicksBestVersion(action.picks)
            is UnifiedLibraryAction.SetSeparatesLibraries -> repository.setSeparatesLibraries(action.separates)
        }
    }
}
