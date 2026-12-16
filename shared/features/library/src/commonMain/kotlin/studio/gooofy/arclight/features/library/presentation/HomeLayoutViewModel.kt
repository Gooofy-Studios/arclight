package studio.gooofy.arclight.features.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.library.domain.HomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HomeLibraries
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import studio.gooofy.arclight.features.library.domain.LibraryRepository

data class HomeLayoutRow(val id: String, val title: String, val subtitle: String, val shown: Boolean, val isRemovable: Boolean)

data class HomeLayoutState(val rows: List<HomeLayoutRow> = emptyList(), val isLoading: Boolean = true)

sealed interface HomeLayoutAction {
    data class Move(val from: Int, val to: Int) : HomeLayoutAction
    data class SetShown(val index: Int, val shown: Boolean) : HomeLayoutAction
    data class Remove(val index: Int) : HomeLayoutAction
}

class HomeLayoutViewModel(
    private val repository: LibraryRepository,
    private val layout: HomeLayoutRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeLayoutState())
    private var libraries = HomeLibraries(emptyList(), emptyList())

    val state: StateFlow<HomeLayoutState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            libraries = HomeLibraries.load(repository)
            layout.saved.collect { publish() }
        }
    }

    fun onAction(action: HomeLayoutAction) {
        val rows = libraries.rows(layout).toMutableList()
        when (action) {
            is HomeLayoutAction.Move -> rows.add(action.to.coerceIn(0, rows.lastIndex), rows.removeAt(action.from))
            is HomeLayoutAction.SetShown -> rows[action.index] = rows[action.index].copy(shown = action.shown)
            is HomeLayoutAction.Remove -> if (rows[action.index].row.isCustom) rows.removeAt(action.index)
        }
        layout.save(rows)
        publish()
    }

    private fun publish() {
        _state.update { it.copy(rows = libraries.rows(layout).map(::layoutRow), isLoading = false) }
    }

    private fun layoutRow(setting: HomeRowSetting) = HomeLayoutRow(
        id = setting.row.toString(),
        title = setting.row.title,
        subtitle = setting.row.subtitle(libraries::serverNames),
        shown = setting.shown,
        isRemovable = setting.row.isCustom,
    )
}
