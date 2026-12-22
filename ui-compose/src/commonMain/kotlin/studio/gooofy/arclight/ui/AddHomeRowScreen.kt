package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.library.presentation.AddHomeRowAction
import studio.gooofy.arclight.features.library.presentation.AddHomeRowState
import studio.gooofy.arclight.features.library.presentation.AddHomeRowViewModel
import studio.gooofy.arclight.features.library.presentation.FilteredRowDraft
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.settingsWidth
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun AddHomeRowScreen(viewModel: AddHomeRowViewModel, onFinished: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { onFinished() }
    }
    val draft = state.draft
    val onBack = if (draft == null) onFinished else { { viewModel.onAction(AddHomeRowAction.CloseLibrary) } }
    BackBarScreen(onBack, contentPadding) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).settingsWidth(),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            if (draft != null) FilteredRowForm(draft, viewModel::onAction) else RowChoices(state, viewModel::onAction)
        }
    }
}

@Composable
private fun RowChoices(state: AddHomeRowState, onAction: (AddHomeRowAction) -> Unit) {
    LargeTitle("Add a row")
    if (state.isLoading) return
    Choices("From a library", state.libraries.map { it.name to AddHomeRowAction.ChooseLibrary(it) }, onAction)
    Choices("From Trakt", state.lists.map { it.name to AddHomeRowAction.AddList(it) }, onAction)
    Choices("Collections", state.collections.map { it.headline to AddHomeRowAction.AddFolder(it) }, onAction)
    Choices("Playlists", state.playlists.map { it.headline to AddHomeRowAction.AddFolder(it) }, onAction)
}

@Composable
private fun Choices(label: String, options: List<Pair<String, AddHomeRowAction>>, onAction: (AddHomeRowAction) -> Unit) {
    if (options.isEmpty()) return
    Column(Modifier.padding(horizontal = ArclightSpace.l)) {
        FieldLabel(label)
        ListCard {
            options.forEachIndexed { index, (title, action) ->
                if (index > 0) ListDivider()
                ListRow(title, onClick = { onAction(action) })
            }
        }
    }
}

@Composable
private fun FilteredRowForm(draft: FilteredRowDraft, onAction: (AddHomeRowAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        LargeTitle(draft.library.name)
        Text(
            "Pick what this row shows. New additions come first.",
            Modifier.padding(horizontal = ArclightSpace.xl),
            style = ArclightTheme.typography.body,
            color = ArclightTheme.colors.muted,
        )
    }
    Box(Modifier.padding(horizontal = ArclightSpace.l)) {
        FilterGroups(draft.groups) { kind, index -> onAction(AddHomeRowAction.ToggleFilter(kind, index)) }
    }
    ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
        ListRow(
            if (draft.canAdd) draft.title else "No filters yet",
            subtitle = if (draft.canAdd) "Row name" else "Choose at least one filter",
            icon = ArclightIcons.Layout,
            showsChevron = false,
        )
    }
    ArclightButton(
        "Add row",
        onClick = { onAction(AddHomeRowAction.AddFiltered) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = ArclightSpace.l),
        enabled = draft.canAdd,
    )
}
