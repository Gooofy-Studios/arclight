package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private fun NewCollectionPanel(onClose: () -> Unit, onCreate: (String) -> Unit) = TvTextPanel("New collection", "Name", "Create", onClose, onDone = onCreate)
