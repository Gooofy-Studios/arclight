package studio.gooofy.arclight.ui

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

private val TileSize = 132.dp
private val TileShape = RoundedCornerShape(40.dp)

@Composable
fun ProfilePickerScreen(
    state: ProfilesState,
    onChoose: (String) -> Unit,
    onAdd: () -> Unit,
    onManage: () -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(vertical = ArclightSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxl),
    ) {
        Wordmark()
        Text("Who's watching?", style = ArclightTheme.typography.largeTitle)
        FlowRow(
            Modifier.width(TileSize * 2 + ArclightSpace.xl),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
            maxItemsInEachRow = 2,
        ) {
            state.tiles.forEach { tile -> ProfileTileView(tile) { onChoose(tile.id) } }
            if (state.canManage) AddProfileTile(onAdd)
        }
        if (state.canManage) ArclightButton("Manage profiles", onManage, style = ButtonStyle.Secondary)
    }
}

@Composable
private fun ProfileTileView(tile: ProfileTile, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TileColumn(onClick) {
        Box {
            ProfileFace(tile.initial, tile.avatar, size = TileSize, shape = TileShape)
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
private fun AddProfileTile(onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TileColumn(onClick) {
        Box(
            Modifier.size(TileSize).background(colors.surface, TileShape).border(1.dp, colors.line, TileShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ArclightIcons.Plus, contentDescription = null, tint = colors.muted, modifier = Modifier.size(40.dp))
        }
        Text("Add profile", style = ArclightTheme.typography.bodyStrong)
        Text(" ", style = ArclightTheme.typography.secondary)
    }
}

@Composable
private fun TileColumn(onClick: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.width(TileSize).clip(RoundedCornerShape(ArclightSpace.s)).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
    ) { content() }
}
