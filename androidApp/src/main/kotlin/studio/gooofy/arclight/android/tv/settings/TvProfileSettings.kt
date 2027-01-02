package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.features.profiles.presentation.ProfilesState
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun TvProfileSettings(state: ProfilesState, onOpen: (ProfileTile) -> Unit, onAdd: () -> Unit, onSwitch: () -> Unit) {
    SettingsPage("Profiles") {
        SettingsGroup(footer = "Choose a profile to change its name, picture, servers or PIN.") {
            state.tiles.forEach { tile ->
                SettingRow(
                    tile.name,
                    { onOpen(tile) },
                    subtitle = tile.detail,
                    opens = true,
                    focusKey = tile.id,
                    trailing = { tint -> if (tile.hasPin) Icon(ArclightIcons.Lock, "Locked", Modifier.size(15.dp), tint) },
                    leading = { ProfileFace(tile.initial, tile.avatar, size = 30.dp) },
                )
            }
            SettingRow("Add profile", onAdd, icon = ArclightIcons.Plus, opens = true)
        }
        if (state.hasProfiles) SettingsGroup { SettingRow("Switch profile", onSwitch, icon = ArclightIcons.Users, opens = true) }
    }
}
