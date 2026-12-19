package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.features.profiles.presentation.ProfilesState
import studio.gooofy.arclight.ui.components.AdaptiveGrid
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val TileMinWidth = 150.dp
private val TileFaceSize = 96.dp

@Composable
fun ManageProfilesScreen(state: ProfilesState, onOpen: (ProfileTile) -> Unit, onAdd: () -> Unit, onBack: () -> Unit, contentPadding: PaddingValues) {
    SettingsPage("Profiles", onBack, contentPadding) {
        if (LocalWindowLayout.current.isTablet) ProfileGrid(state, onOpen, onAdd) else ProfileList(state, onOpen, onAdd)
    }
}

@Composable
private fun ProfileGrid(state: ProfilesState, onOpen: (ProfileTile) -> Unit, onAdd: () -> Unit) {
    AdaptiveGrid(TileMinWidth, ArclightSpace.l) {
        state.tiles.forEach { tile ->
            ProfileCard(tile.name, tile.detail, onClick = { onOpen(tile) }, badge = { if (tile.hasPin) LockIcon() }) {
                ProfileFace(tile.initial, tile.avatar, size = TileFaceSize)
            }
        }
        ProfileCard("Add profile", detail = null, onClick = onAdd) {
            Box(Modifier.size(TileFaceSize).clip(CircleShape).background(ArclightTheme.colors.raised), contentAlignment = Alignment.Center) {
                Icon(ArclightIcons.Plus, contentDescription = null, tint = ArclightTheme.colors.muted, modifier = Modifier.size(36.dp))
            }
        }
    }
}

@Composable
private fun ProfileCard(
    name: String,
    detail: String?,
    onClick: () -> Unit,
    badge: @Composable () -> Unit = {},
    face: @Composable () -> Unit,
) {
    ListCard {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = ArclightSpace.xl, horizontal = ArclightSpace.m),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
        ) {
            face()
            Row(Modifier.padding(top = ArclightSpace.s), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = ArclightTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                badge()
            }
            Text(detail ?: " ", style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted, maxLines = 1, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ProfileList(state: ProfilesState, onOpen: (ProfileTile) -> Unit, onAdd: () -> Unit) {
    ListCard {
        state.tiles.forEach { tile ->
            ListRow(
                tile.name,
                subtitle = tile.detail,
                onClick = { onOpen(tile) },
                leading = { ProfileFace(tile.initial, tile.avatar, size = 40.dp) },
                trailing = { if (tile.hasPin) LockIcon() },
            )
            ListDivider()
        }
        ListRow("Add profile", icon = ArclightIcons.Plus, onClick = onAdd)
    }
}

@Composable
private fun LockIcon() {
    Icon(ArclightIcons.Lock, contentDescription = "Locked", tint = ArclightTheme.colors.muted, modifier = Modifier.size(18.dp))
}
