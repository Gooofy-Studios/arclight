package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.account.presentation.AccountCopy
import studio.gooofy.arclight.features.account.presentation.AccountState
import studio.gooofy.arclight.features.account.presentation.settingsValue
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.features.pro.presentation.ProState
import studio.gooofy.arclight.features.pro.presentation.summary
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.ServersCopy
import studio.gooofy.arclight.features.trakt.presentation.TraktCopy
import studio.gooofy.arclight.features.trakt.presentation.TraktState
import studio.gooofy.arclight.features.trakt.presentation.settingsValue
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.OnTabReselected
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.fadesUnderStatusBar
import studio.gooofy.arclight.ui.components.settingsWidth
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

enum class SettingsLink { Servers, Playback, Subtitles, HomeScreen, Appearance, Motion, Profiles, Account, Trakt, About }

private val ProfileCardShape = RoundedCornerShape(24.dp)

@Composable
fun SettingsScreen(
    serverCount: Int,
    themeName: String,
    pro: ProState,
    account: AccountState,
    trakt: TraktState,
    profile: ProfileTile?,
    profileCount: Int,
    onOpen: (SettingsLink) -> Unit,
    contentPadding: PaddingValues,
    selected: SettingsLink? = null,
) {
    val scrollState = rememberScrollState()
    OnTabReselected { scrollState.animateScrollTo(0) }
    Column(
        Modifier.fillMaxSize().fadesUnderStatusBar(contentPadding.calculateTopPadding()).verticalScroll(scrollState).padding(contentPadding).settingsWidth(),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle("Settings")
        Column(Modifier.padding(horizontal = ArclightSpace.l), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
            ProfileCard(profile, pro.summary(profileCount)) { onOpen(SettingsLink.Profiles) }
            ListCard {
                ListRow(ServersCopy.TITLE, icon = ArclightIcons.Server, value = "$serverCount", onClick = { onOpen(SettingsLink.Servers) }, isSelected = selected == SettingsLink.Servers)
                ListDivider()
                ListRow("Playback", icon = ArclightIcons.Play, onClick = { onOpen(SettingsLink.Playback) }, isSelected = selected == SettingsLink.Playback)
                ListDivider()
                ListRow("Subtitles", icon = ArclightIcons.Cc, onClick = { onOpen(SettingsLink.Subtitles) }, isSelected = selected == SettingsLink.Subtitles)
                ListDivider()
                ListRow("Home screen", icon = ArclightIcons.Layout, onClick = { onOpen(SettingsLink.HomeScreen) }, isSelected = selected == SettingsLink.HomeScreen)
                ListDivider()
                ListRow("Appearance", icon = ArclightIcons.Palette, value = themeName, onClick = { onOpen(SettingsLink.Appearance) }, isSelected = selected == SettingsLink.Appearance)
                ListDivider()
                ListRow("Motion and effects", icon = ArclightIcons.Sparkle, onClick = { onOpen(SettingsLink.Motion) }, isSelected = selected == SettingsLink.Motion)
            }
            ListCard {
                ListRow("Profiles", icon = ArclightIcons.Users, onClick = { onOpen(SettingsLink.Profiles) }, isSelected = selected == SettingsLink.Profiles)
                ListDivider()
                ListRow(
                    AccountCopy.TITLE,
                    icon = ArclightIcons.Key,
                    value = account.settingsValue.takeIf { account.isAvailable },
                    onClick = { onOpen(SettingsLink.Account) },
                    isSelected = selected == SettingsLink.Account,
                )
                ListDivider()
                ListRow(TraktCopy.TITLE, icon = ArclightIcons.Trakt, value = trakt.settingsValue, onClick = { onOpen(SettingsLink.Trakt) }, isSelected = selected == SettingsLink.Trakt)
                ListDivider()
                ListRow(AboutCopy.TITLE, icon = ArclightIcons.Info, onClick = { onOpen(SettingsLink.About) }, isSelected = selected == SettingsLink.About)
            }
        }
    }
}

@Composable
private fun ProfileCard(profile: ProfileTile?, summary: String, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ProfileCardShape)
            .background(colors.surface)
            .border(1.dp, colors.line, ProfileCardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = ArclightSpace.m, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileFace(profile?.initial.orEmpty(), profile?.avatar ?: 0)
        Column(Modifier.weight(1f)) {
            Text(profile?.name.orEmpty(), style = ArclightTheme.typography.bodyStrong)
            Text(summary, style = ArclightTheme.typography.secondary, color = colors.muted)
        }
        Icon(ArclightIcons.Chev, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
    }
}
