package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.TvButton
import studio.gooofy.arclight.android.tv.TvChoice
import studio.gooofy.arclight.android.tv.TvChoicePanel
import studio.gooofy.arclight.android.tv.TvFilterPanel
import studio.gooofy.arclight.android.tv.TvLoading
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.library.presentation.AddHomeRowAction
import studio.gooofy.arclight.features.library.presentation.AddHomeRowViewModel
import studio.gooofy.arclight.features.library.presentation.HomeLayoutAction
import studio.gooofy.arclight.features.library.presentation.HomeLayoutRow
import studio.gooofy.arclight.features.library.presentation.HomeLayoutState
import studio.gooofy.arclight.features.library.presentation.HomeLayoutViewModel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.label
import studio.gooofy.arclight.features.playback.presentation.rows
import studio.gooofy.arclight.features.settings.presentation.AppearanceAction
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.theme.ArclightIcons

private enum class RowMove(val label: String) { Show("Show"), Hide("Hide"), Up("Move up"), Down("Move down"), Poster("Poster shape"), Remove("Remove") }

@Composable
fun TvHomeSettings(viewModel: HomeLayoutViewModel, appearance: AppearanceViewModel, onAddRow: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by appearance.state.collectAsStateWithLifecycle()
    var editedId by remember { mutableStateOf<String?>(null) }
    SettingsPage("Home screen") {
        SettingsGroup {
            SwitchRow("Play from Continue watching", settings.resumeCardsPlay, { appearance.onAction(AppearanceAction.PlayFromResumeCards(it)) }, "Choosing a card starts it instead of opening its details")
            SwitchRow("Online ratings", settings.showsOnlineRatings, { appearance.onAction(AppearanceAction.ShowOnlineRatings(it)) }, "IMDb and Rotten Tomatoes ratings on details pages, from Trakt")
        }
        SettingsGroup("Rows", "Choose a row to move, hide or change it.") {
            state.rows.forEach { row ->
                SettingRow(row.title, { editedId = row.id }, subtitle = row.subtitle, value = if (row.shown) null else "Hidden", opens = true, focusKey = row.id)
            }
            SettingRow("Add a row", onAddRow, subtitle = "A genre, collection, playlist, filter or Trakt list", icon = ArclightIcons.Plus, opens = true)
        }
    }
    val index = state.rows.indexOfFirst { it.id == editedId }
    if (index >= 0) RowPanel(state, index, viewModel::onAction) { editedId = null }
}

@Composable
private fun RowPanel(state: HomeLayoutState, index: Int, onAction: (HomeLayoutAction) -> Unit, onClose: () -> Unit) {
    val row = state.rows[index]
    var picksPoster by remember { mutableStateOf(false) }
    if (picksPoster) {
        val options = state.posterOptions
        TvChoicePanel("Poster shape", options.map { TvChoice(it.label, isSelected = it == row.poster) }, onClose, row.title) {
            onAction(HomeLayoutAction.SetPoster(index, options[it]))
            onClose()
        }
        return
    }
    val moves = row.moves(index, state.rows.lastIndex)
    TvChoicePanel(row.title, moves.map { TvChoice(it.label, row.poster.label.takeIf { _ -> it == RowMove.Poster }) }, onClose, row.subtitle) {
        when (moves[it]) {
            RowMove.Show -> onAction(HomeLayoutAction.SetShown(index, true))
            RowMove.Hide -> onAction(HomeLayoutAction.SetShown(index, false))
            RowMove.Up -> onAction(HomeLayoutAction.Move(index, index - 1))
            RowMove.Down -> onAction(HomeLayoutAction.Move(index, index + 1))
            RowMove.Remove -> onAction(HomeLayoutAction.Remove(index))
            RowMove.Poster -> picksPoster = true
        }
        if (moves[it] == RowMove.Remove) onClose()
    }
}

private fun HomeLayoutRow.moves(index: Int, last: Int): List<RowMove> = listOfNotNull(
    RowMove.Up.takeIf { index > 0 },
    RowMove.Down.takeIf { index < last },
    if (shown) RowMove.Hide else RowMove.Show,
    RowMove.Poster.takeIf { choosesPoster },
    RowMove.Remove.takeIf { isRemovable },
)

@Composable
fun TvAddHomeRow(viewModel: AddHomeRowViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.effects.collect { onFinished() } }
    val act = viewModel::onAction
    SettingsPage("Add a row") {
        if (state.isLoading) TvLoading(rememberEntry(), Modifier.fillMaxWidth().padding(top = 60.dp))
        else {
            RowChoices("From a library", state.libraries.map { it.name to AddHomeRowAction.ChooseLibrary(it) }, act)
            RowChoices("From Trakt", state.lists.map { it.name to AddHomeRowAction.AddList(it) }, act)
            RowChoices("Collections", state.collections.map { it.headline to AddHomeRowAction.AddFolder(it) }, act)
            RowChoices("Playlists", state.playlists.map { it.headline to AddHomeRowAction.AddFolder(it) }, act)
        }
    }
    state.draft?.let { draft ->
        TvFilterPanel(
            draft.library.name,
            draft.groups,
            onToggle = { kind, index -> act(AddHomeRowAction.ToggleFilter(kind, index)) },
            onClose = { act(AddHomeRowAction.CloseLibrary) },
            message = if (draft.canAdd) "Row name: ${draft.title}" else "Pick what this row shows. New additions come first.",
        ) {
            TvButton("Add row", { act(AddHomeRowAction.AddFiltered) }, enabled = draft.canAdd)
        }
    }
}

@Composable
private fun RowChoices(title: String, options: List<Pair<String, AddHomeRowAction>>, onAction: (AddHomeRowAction) -> Unit) {
    if (options.isEmpty()) return
    SettingsGroup(title) {
        options.forEachIndexed { index, (name, action) -> SettingRow(name, { onAction(action) }, opens = action is AddHomeRowAction.ChooseLibrary, focusKey = "$title $index") }
    }
}
