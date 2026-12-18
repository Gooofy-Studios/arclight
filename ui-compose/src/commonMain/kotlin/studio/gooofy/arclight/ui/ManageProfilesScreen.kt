package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.features.profiles.presentation.ProfilesState
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.SettingsMaxWidth
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun ManageProfilesScreen(state: ProfilesState, onOpen: (ProfileTile) -> Unit, onAdd: () -> Unit, onBack: () -> Unit, contentPadding: PaddingValues) {
    BackBarScreen(onBack, contentPadding) { padding -> ProfileList(state, onOpen, onAdd, padding) }
}

@Composable
private fun ProfileList(state: ProfilesState, onOpen: (ProfileTile) -> Unit, onAdd: () -> Unit, contentPadding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle("Profiles")
        ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
            state.tiles.forEach { tile ->
                ListRow(
                    tile.name,
                    subtitle = tile.detail,
                    onClick = { onOpen(tile) },
                    leading = { ProfileFace(tile.initial, tile.avatar, size = 40.dp) },
                    trailing = {
                        if (tile.hasPin) Icon(ArclightIcons.Lock, contentDescription = "Locked", tint = ArclightTheme.colors.muted, modifier = Modifier.size(18.dp))
                    },
                )
                ListDivider()
            }
            ListRow("Add profile", icon = ArclightIcons.Plus, onClick = onAdd)
        }
    }
}
