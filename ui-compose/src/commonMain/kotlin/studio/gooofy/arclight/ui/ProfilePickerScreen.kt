package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.Dp
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.features.profiles.presentation.ProfilesState
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PhoneTileSize = 132.dp
private val TabletTileSize = 170.dp
private val TabletTileSpacing = 44.dp
private const val TILE_CORNER = 0.3f
private const val MAX_TABLET_COLUMNS = 5

@Composable
fun ProfilePickerScreen(
    state: ProfilesState,
    onChoose: (String) -> Unit,
    onAdd: () -> Unit,
    onManage: () -> Unit,
    contentPadding: PaddingValues,
) {
    val window = LocalWindowLayout.current
    val tileSize = if (window.isTablet) TabletTileSize else PhoneTileSize
    val spacing = if (window.isTablet) TabletTileSpacing else ArclightSpace.xl
    val tileCount = state.tiles.size + if (state.canManage) 1 else 0
    val columns = if (window.isTablet) window.fitColumns(tileSize, spacing).coerceIn(2, tileCount.coerceIn(2, MAX_TABLET_COLUMNS)) else 2
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(contentPadding).padding(vertical = ArclightSpace.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxl, Alignment.CenterVertically),
        ) {
            Wordmark()
            Text("Who's watching?", style = ArclightTheme.typography.largeTitle)
            FlowRow(
                Modifier.width(tileSize * columns + spacing * (columns - 1)),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(spacing),
                maxItemsInEachRow = columns,
            ) {
                state.tiles.forEach { tile -> ProfileTileView(tile, tileSize) { onChoose(tile.id) } }
                if (state.canManage) AddProfileTile(tileSize, onAdd)
            }
            if (state.canManage) ArclightButton("Manage profiles", onManage, style = ButtonStyle.Secondary)
        }
    }
}

private fun tileShape(size: Dp) = RoundedCornerShape(size * TILE_CORNER)

@Composable
private fun ProfileTileView(tile: ProfileTile, size: Dp, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TileColumn(size, onClick) {
        Box {
            ProfileFace(tile.initial, tile.avatar, size = size, shape = tileShape(size))
            if (tile.hasPin) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(ArclightSpace.xs).size(34.dp).background(colors.raised, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(ArclightIcons.Lock, contentDescription = "Locked", tint = colors.text, modifier = Modifier.size(16.dp))
                }
            }
        }
        Text(tile.name, style = ArclightTheme.typography.bodyStrong, maxLines = 1)
        Text(tile.detail ?: " ", style = ArclightTheme.typography.secondary, color = colors.muted)
    }
}

@Composable
private fun AddProfileTile(size: Dp, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    val shape = tileShape(size)
    TileColumn(size, onClick) {
        Box(
            Modifier.size(size).background(colors.surface, shape).border(1.dp, colors.line, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ArclightIcons.Plus, contentDescription = null, tint = colors.muted, modifier = Modifier.size(40.dp))
        }
        Text("Add profile", style = ArclightTheme.typography.bodyStrong)
        Text(" ", style = ArclightTheme.typography.secondary)
    }
}

@Composable
private fun TileColumn(size: Dp, onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.width(size).clip(RoundedCornerShape(ArclightSpace.s)).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
    ) { content() }
}
