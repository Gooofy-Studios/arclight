package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.presentation.CollectionPicker
import studio.gooofy.arclight.features.library.presentation.ItemMenu
import studio.gooofy.arclight.features.library.presentation.ItemMenuAction
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.ItemMenuViewModel
import studio.gooofy.arclight.features.library.presentation.WatchPrompt
import studio.gooofy.arclight.features.library.presentation.episodeLabel
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.ui.components.Toast
import studio.gooofy.arclight.ui.icon
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

class TvItemMenu(val open: (MediaItem, HomeRow?) -> Unit, val select: (MediaItem, ItemMenuEntry) -> Unit)

val LocalTvItemMenu = staticCompositionLocalOf { TvItemMenu({ _, _ -> }, { _, _ -> }) }

@Composable
fun TvItemMenuHost(viewModel: ItemMenuViewModel, onPlay: (MediaItem) -> Unit, onOpen: (MediaItem) -> Unit, content: @Composable () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf<ItemMenu?>(null) }
    val actions = remember(viewModel) {
        TvItemMenu(
            open = { item, row -> shown = ItemMenu(item, row).takeIf { it.entries.isNotEmpty() } },
            select = { item, entry -> viewModel.onAction(ItemMenuAction.Select(ItemMenu(item), entry)) },
        )
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalTvItemMenu provides actions, content = content)
        state.notice?.let { Toast(it.text, Modifier.align(Alignment.BottomCenter).padding(bottom = TvSpace.top)) }
    }
    shown?.let { menu ->
        MenuPanel(menu, onClose = { shown = null }) { entry ->
            shown = null
            when (entry) {
                ItemMenuEntry.Play -> onPlay(menu.item)
                ItemMenuEntry.ShowDetails -> onOpen(menu.item)
                else -> viewModel.onAction(ItemMenuAction.Select(menu, entry))
            }
        }
    }
    state.watchPrompt?.let { WatchPromptPanel(it, viewModel::onAction) }
    state.picker?.let { CollectionPanel(it, viewModel::onAction) }
}

@Composable
private fun MenuPanel(menu: ItemMenu, onClose: () -> Unit, onSelect: (ItemMenuEntry) -> Unit) {
    val entries = menu.entries
    TvChoicePanel(menu.item.headline, entries.map { TvChoice(menu.label(it), icon = it.icon) }, onClose, menu.item.episodeLabel) { onSelect(entries[it]) }
}

@Composable
private fun WatchPromptPanel(prompt: WatchPrompt, onAction: (ItemMenuAction) -> Unit) {
    TvChoicePanel(prompt.title, listOf(TvChoice(prompt.allLabel), TvChoice(prompt.oneLabel)), { onAction(ItemMenuAction.DismissWatchPrompt) }, prompt.message) { index ->
        onAction(ItemMenuAction.AnswerWatchPrompt(includeOthers = index == 0))
    }
}

@Composable
private fun CollectionPanel(picker: CollectionPicker, onAction: (ItemMenuAction) -> Unit) {
    var isNaming by remember { mutableStateOf(false) }
    if (isNaming) return NewCollectionPanel(onClose = { isNaming = false }) { onAction(ItemMenuAction.CreateCollection(it)) }
    val choices = listOf(TvChoice("New collection", icon = ArclightIcons.Plus)) + picker.collections.map { TvChoice(it.title, icon = ArclightIcons.Layout) }
    TvChoicePanel("Add to collection", choices, { onAction(ItemMenuAction.ClosePicker) }, "Loading collections".takeIf { picker.isLoading }) { index ->
        if (index == 0) isNaming = true else onAction(ItemMenuAction.PickCollection(picker.collections[index - 1]))
    }
}

@Composable
private fun NewCollectionPanel(onClose: () -> Unit, onCreate: (String) -> Unit) {
    val entry = rememberEntry()
    var name by remember { mutableStateOf("") }
    TvPanel("New collection", entry, onClose) {
        Box(Modifier.padding(vertical = 18.dp).fillMaxWidth().height(42.dp).background(ArclightTheme.colors.raised, CircleShape), contentAlignment = Alignment.CenterStart) {
            TvFieldText(name, "Name", isActive = true, Modifier.padding(horizontal = 18.dp))
        }
        TvKeyboard(name, { name = it }, TvKeyboardKind.Full, TvPanelContentWidth, 41.dp, entry)
        TvButton("Create", { onCreate(name) }, Modifier.padding(top = 18.dp).fillMaxWidth(), enabled = name.isNotBlank())
    }
}
