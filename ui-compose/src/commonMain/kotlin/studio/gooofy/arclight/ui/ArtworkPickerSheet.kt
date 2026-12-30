package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.features.library.presentation.ArtworkPicker
import studio.gooofy.arclight.features.library.presentation.ItemMenuAction
import studio.gooofy.arclight.features.library.presentation.label
import studio.gooofy.arclight.features.library.presentation.resolution
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightSheet
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.Chip
import studio.gooofy.arclight.ui.components.ChipGroup
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.EmptyState
import studio.gooofy.arclight.ui.components.ErrorCard
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.POSTER_RATIO
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.WIDE_RATIO
import studio.gooofy.arclight.ui.components.WatchedTick
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val MaxTabletWidth = 1000.dp

private data class TileSizes(val posterWidth: Dp, val wideWidth: Dp, val logoHeight: Dp)

private val PhoneTiles = TileSizes(posterWidth = 104.dp, wideWidth = 150.dp, logoHeight = 56.dp)
private val TabletTiles = TileSizes(posterWidth = 160.dp, wideWidth = 260.dp, logoHeight = 88.dp)

private val tiles: TileSizes
    @Composable get() = if (LocalWindowLayout.current.isTablet) TabletTiles else PhoneTiles

@Composable
internal fun ArtworkPickerSheet(picker: ArtworkPicker, onAction: (ItemMenuAction) -> Unit) {
    val tabletWidth = minOf(LocalWindowLayout.current.contentWidth, MaxTabletWidth)
    ArclightSheet({ onAction(ItemMenuAction.CloseArtworkPicker) }, skipsPartialExpansion = true, tabletWidth = tabletWidth) {
        Header(picker, onAction)
        Choices(picker, onAction)
        Footer(picker, onAction)
    }
}

@Composable
private fun Header(picker: ArtworkPicker, onAction: (ItemMenuAction) -> Unit) {
    Column(Modifier.padding(horizontal = ArclightSpace.l), verticalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Change artwork", style = ArclightTheme.typography.title, modifier = Modifier.weight(1f))
            CircleButton(ArclightIcons.X, "Close", { onAction(ItemMenuAction.CloseArtworkPicker) })
        }
        Text(picker.note, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted)
        SegmentedControl(ArtworkKind.entries.map { it to it.label }, picker.kind, { onAction(ItemMenuAction.SelectArtworkKind(it)) })
    }
}

@Composable
private fun ColumnScope.Choices(picker: ArtworkPicker, onAction: (ItemMenuAction) -> Unit) {
    val options = picker.options
    val error = picker.error
    if (!options.isNullOrEmpty()) return ArtworkGrid(picker, options, onAction)
    Box(Modifier.weight(1f).fillMaxWidth().padding(ArclightSpace.l), contentAlignment = Alignment.Center) {
        when {
            options != null -> EmptyState(picker.emptyMessage, message = null)
            error != null -> ErrorCard(error, onRetry = { onAction(ItemMenuAction.SelectArtworkKind(picker.kind)) })
            else -> LoadingDial()
        }
    }
}

@Composable
private fun ColumnScope.ArtworkGrid(picker: ArtworkPicker, options: List<ArtworkOption>, onAction: (ItemMenuAction) -> Unit) {
    val kind = picker.kind
    LazyVerticalGrid(
        GridCells.Adaptive(if (kind == ArtworkKind.Poster) tiles.posterWidth else tiles.wideWidth),
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(ArclightSpace.l),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
    ) {
        picker.currentUrl?.let { url ->
            item {
                ArtworkChoice(url, kind, "Current ${kind.label}", caption = "In use", isSelected = picker.selected == null) { onAction(ItemMenuAction.SelectArtwork(null)) }
            }
        }
        itemsIndexed(options) { index, option ->
            ArtworkChoice(option.previewUrl, kind, "${kind.label} ${index + 1}", option.resolution, isSelected = option == picker.selected) {
                onAction(ItemMenuAction.SelectArtwork(option))
            }
        }
    }
}

@Composable
private fun ArtworkChoice(url: String, kind: ArtworkKind, label: String, caption: String?, isSelected: Boolean, onClick: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxs)) {
        ArtworkTile(url, kind, label, isSelected, onClick)
        caption?.let {
            Text(it, Modifier.fillMaxWidth(), style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ArtworkTile(url: String, kind: ArtworkKind, label: String, isSelected: Boolean, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(ArclightRadius.m)
    Box(Modifier.clip(shape).selectable(isSelected, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = label }) {
        Box(Modifier.aspectRatio(if (kind == ArtworkKind.Poster) POSTER_RATIO else WIDE_RATIO).clearAndSetSemantics {}) {
            if (kind == ArtworkKind.Logo) LogoTile(url) else Artwork(url, null, Modifier.fillMaxSize())
            if (isSelected) {
                Box(Modifier.fillMaxSize().border(3.dp, colors.accent, shape))
                WatchedTick(Modifier.align(Alignment.TopEnd).padding(ArclightSpace.xs))
            }
        }
    }
}

@Composable
private fun LogoTile(url: String) {
    val background = ArclightTheme.colors.raised
    Box(Modifier.fillMaxSize().background(background).padding(ArclightSpace.s), contentAlignment = Alignment.Center) {
        Logo(url, title = "", tiles.logoHeight, Modifier, Alignment.Center, maxWidth = Dp.Infinity, background = background)
    }
}

@Composable
private fun Footer(picker: ArtworkPicker, onAction: (ItemMenuAction) -> Unit) {
    Column(Modifier.padding(ArclightSpace.l), verticalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
        picker.error?.takeIf { picker.options != null }?.let {
            Text(it, Modifier.fillMaxWidth(), style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.danger, textAlign = TextAlign.Center)
        }
        if (picker.asksForServers) ServerChoice(picker, onAction)
        ArclightButton(
            picker.applyLabel,
            onClick = { onAction(ItemMenuAction.ApplyArtwork) },
            modifier = Modifier.fillMaxWidth(),
            enabled = picker.canApply || picker.isSaving,
            isLoading = picker.isSaving,
        )
    }
}

@Composable
private fun ServerChoice(picker: ArtworkPicker, onAction: (ItemMenuAction) -> Unit) {
    ChipGroup(
        "Save to",
        picker.servers.map { Chip(it.name, it.isSelected) },
        onToggle = { onAction(ItemMenuAction.ToggleArtworkServer(picker.servers[it].sourceId)) },
    )
}
