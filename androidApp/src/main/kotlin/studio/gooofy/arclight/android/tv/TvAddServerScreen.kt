package studio.gooofy.arclight.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.setup.PhoneSetupInvite
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerCopy
import studio.gooofy.arclight.features.sources.presentation.AddServerEffect
import studio.gooofy.arclight.features.sources.presentation.AddServerState
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import studio.gooofy.arclight.features.sources.presentation.summary
import studio.gooofy.arclight.ui.components.InlineDial
import studio.gooofy.arclight.ui.components.ServerLogo
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun TvAddServerScreen(viewModel: AddServerViewModel, invite: PhoneSetupInvite?, onCoversMenu: (Boolean) -> Unit, onServerAdded: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { if (it == AddServerEffect.ServerAdded) onServerAdded() }
    }
    val kind = state.kind
    val link = state.link
    if (kind == null) {
        SourcePicker(state, hasPhoneSetup = invite != null, viewModel::onAction)
        return
    }
    BackHandler { viewModel.onAction(AddServerAction.BackToSources) }
    DisposableEffect(Unit) {
        onCoversMenu(true)
        onDispose { onCoversMenu(false) }
    }
    if (link == null) TvConnectScreen(state, kind, invite, viewModel::onAction) else TvLinkScreen(link, kind, viewModel::onAction)
}

@Composable
private fun SourcePicker(state: AddServerState, hasPhoneSetup: Boolean, onAction: (AddServerAction) -> Unit) {
    val entry = rememberEntry()
    TvPage(entry) {
        Column(Modifier.fillMaxSize().padding(start = TvSpace.content, top = TvSpace.top), Arrangement.spacedBy(28.dp)) {
            TvHeading(AddServerCopy.TITLE, AddServerCopy.MESSAGE)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvSectionTitle(AddServerCopy.searchTitle(state))
                    if (state.isSearching) InlineDial()
                }
                DiscoveredServers(state, onAction)
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TvSectionTitle("Or choose a type", isCurrent = false)
                Row(horizontalArrangement = Arrangement.spacedBy(TvSpace.card)) {
                    AddServerCopy.kinds.forEachIndexed { index, kind ->
                        SourceTile(kind, Modifier.entersAt(entry, index == 0)) { onAction(AddServerAction.ChooseKind(kind)) }
                    }
                }
            }
        }
        if (hasPhoneSetup) {
            Text(
                "Typing is easier on your phone. Choose a type, then scan the code it shows.",
                Modifier.align(Alignment.BottomStart).padding(start = TvSpace.content, bottom = TvSpace.top),
                style = TvText.overview,
                color = ArclightTheme.colors.muted,
            )
        }
    }
}

@Composable
private fun DiscoveredServers(state: AddServerState, onAction: (AddServerAction) -> Unit) {
    if (state.discovered.isEmpty()) {
        TvButton(AddServerCopy.SEARCH_AGAIN, { onAction(AddServerAction.SearchAgain) }, isPrimary = false, enabled = !state.isSearching)
        return
    }
    LazyRow(Modifier.offset(x = -TvSpace.ring), contentPadding = PaddingValues(start = TvSpace.ring, end = TvSpace.edge), horizontalArrangement = Arrangement.spacedBy(TvSpace.card)) {
        itemsIndexed(state.discovered) { _, server ->
            TvListRow(server.name, { onAction(AddServerAction.ChooseDiscovered(server)) }, Modifier.width(300.dp), server.summary) { ServerLogo(server.kind, 30.dp) }
        }
    }
}

@Composable
private fun SourceTile(kind: SourceKind, modifier: Modifier, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, 15.dp, modifier.size(240.dp, 125.dp), container = colors.surface, contentAlignment = Alignment.TopStart) { isFocused ->
        Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.SpaceBetween) {
            ServerLogo(kind, 36.dp)
            Column {
                Text(kind.label, style = TvText.key, color = if (isFocused) colors.onAccent else colors.text)
                Text(kind.summary, style = TvText.detail, color = if (isFocused) colors.onAccent else colors.muted, maxLines = 1)
            }
        }
    }
}
