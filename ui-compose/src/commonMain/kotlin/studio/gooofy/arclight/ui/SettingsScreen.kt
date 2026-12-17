package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.account.presentation.AccountCopy
import studio.gooofy.arclight.features.account.presentation.AccountState
import studio.gooofy.arclight.features.account.presentation.settingsValue as accountSettingsValue
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.presentation.EpisodeSettings
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsEffect
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.pro.presentation.PaywallCopy
import studio.gooofy.arclight.features.pro.presentation.ProState
import studio.gooofy.arclight.features.pro.presentation.settingsValue
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.ui.components.ArclightToggle
import studio.gooofy.arclight.ui.components.Avatar
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

internal val SettingsMaxWidth = 640.dp

private const val DOWNLOAD_WHOLE_VIDEO_TITLE = "Download whole video"
private const val WARNS_AWAY_TITLE = "Warn when away from your server"
private const val WARNS_AWAY_DETAIL = "Asks before a video plays over the internet."
private const val TRAILERS_IN_APP_TITLE = "Play trailers in Arclight"
private const val TRAILERS_IN_APP_DETAIL = "Off opens YouTube trailers in YouTube."
private const val DOWNLOAD_WHOLE_VIDEO_DETAIL = "On your server's network only. Makes seeking instant and is deleted when you close the player."

@Composable
fun SettingsScreen(
    homeViewModel: HomeViewModel,
    appearance: AppearanceSettings,
    playback: PlaybackSettingsViewModel,
    pro: ProState,
    onOpenPaywall: () -> Unit,
    onManageSubscription: () -> Unit,
    account: AccountState,
    onOpenAccount: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenHomeLayout: () -> Unit,
    profileName: String?,
    onOpenProfiles: () -> Unit,
    onOpenAudioLanguage: () -> Unit,
    onAddServer: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by homeViewModel.state.collectAsStateWithLifecycle()
    val audioLanguage by playback.audioLanguage.collectAsStateWithLifecycle()
    val watchedThreshold by playback.watchedThreshold.collectAsStateWithLifecycle()
    val downloadsWholeVideo by playback.downloadsWholeVideo.collectAsStateWithLifecycle()
    val warnsAwayFromServer by playback.warnsAwayFromServer.collectAsStateWithLifecycle()
    val playsTrailersInApp by playback.playsTrailersInApp.collectAsStateWithLifecycle()
    val episodes by playback.episodes.collectAsStateWithLifecycle()
    val subtitleStyle by playback.subtitleStyle.collectAsStateWithLifecycle()
    LaunchedEffect(playback) {
        playback.effects.collect { if (it == PlaybackSettingsEffect.ShowPaywall) onOpenPaywall() }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle("Settings")
        if (pro.isAvailable) ProCard(pro, onOpenPaywall, onManageSubscription)
        if (account.isAvailable) {
            ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
                ListRow(AccountCopy.TITLE, icon = ArclightIcons.User, value = account.accountSettingsValue, onClick = onOpenAccount)
            }
        }
        Column(Modifier.padding(horizontal = ArclightSpace.l)) {
            FieldLabel("Servers")
            ListCard {
                state.servers.forEach { server ->
                    ServerRow(server) { homeViewModel.onAction(HomeAction.RemoveServer(server.sourceId)) }
                    ListDivider()
                }
                ListRow(
                    "Add a server",
                    icon = ArclightIcons.Plus,
                    onClick = { if (pro.canAddServer(state.servers.size)) onAddServer() else onOpenPaywall() },
                )
            }
        }
        ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
            ListRow("Profiles", icon = ArclightIcons.Users, value = profileName, onClick = onOpenProfiles)
            ListDivider()
            ListRow("Home screen", icon = ArclightIcons.Layout, onClick = onOpenHomeLayout)
            ListDivider()
            ListRow("Appearance", icon = ArclightIcons.Palette, value = appearance.theme.name, onClick = onOpenAppearance)
        }
        Column(Modifier.padding(horizontal = ArclightSpace.l)) {
            FieldLabel("Playback")
            ListCard {
                ListRow("Audio language", icon = ArclightIcons.Globe, value = audioLanguage.label, onClick = onOpenAudioLanguage)
                ListDivider()
                OptionMenu(
                    playback.watchedThresholds.map { MenuOption(it, it.label) },
                    watchedThreshold,
                    onSelect = { playback.onAction(PlaybackSettingsAction.SelectWatchedThreshold(it)) },
                ) { open ->
                    ListRow("Mark as watched at", icon = ArclightIcons.CheckCircle, value = watchedThreshold.label, onClick = open)
                }
                ListDivider()
                ListRow(
                    DOWNLOAD_WHOLE_VIDEO_TITLE,
                    subtitle = DOWNLOAD_WHOLE_VIDEO_DETAIL,
                    trailing = {
                        ArclightToggle(downloadsWholeVideo, { playback.onAction(PlaybackSettingsAction.SetDownloadsWholeVideo(it)) })
                    },
                )
                ListDivider()
                ListRow(
                    WARNS_AWAY_TITLE,
                    subtitle = WARNS_AWAY_DETAIL,
                    trailing = {
                        ArclightToggle(warnsAwayFromServer, { playback.onAction(PlaybackSettingsAction.SetWarnsAwayFromServer(it)) })
                    },
                )
                ListDivider()
                ListRow(
                    TRAILERS_IN_APP_TITLE,
                    subtitle = TRAILERS_IN_APP_DETAIL,
                    trailing = {
                        ArclightToggle(playsTrailersInApp, { playback.onAction(PlaybackSettingsAction.SetPlaysTrailersInApp(it)) })
                    },
                )
            }
        }
        SubtitleStyleSettings(subtitleStyle, playback)
        EpisodeSettings(episodes, playback.skipModes, playback::onAction)
    }
}

@Composable
private fun ProCard(pro: ProState, onOpenPaywall: () -> Unit, onManageSubscription: () -> Unit) {
    ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
        if (pro.status.isActive) {
            ListRow(PaywallCopy.TITLE, icon = ArclightIcons.Sparkle, value = pro.settingsValue, showsChevron = false)
            if (!pro.status.isLifetime) {
                ListDivider()
                ListRow("Manage subscription", icon = ArclightIcons.Pencil, onClick = onManageSubscription)
            }
        } else {
            ListRow("Get Arclight Pro", icon = ArclightIcons.Sparkle, subtitle = "Unlimited servers and automatic skip", onClick = onOpenPaywall)
        }
    }
}

@Composable
private fun EpisodeSettings(settings: EpisodeSettings, skipModes: List<SkipMode>, onAction: (PlaybackSettingsAction) -> Unit) {
    Column(Modifier.padding(horizontal = ArclightSpace.l)) {
        FieldLabel("Episodes")
        ListCard {
            SkipRow("Skip intro", settings.introSkip, skipModes) { onAction(PlaybackSettingsAction.SelectIntroSkip(it)) }
            ListDivider()
            SkipRow("Skip credits", settings.creditsSkip, skipModes) { onAction(PlaybackSettingsAction.SelectCreditsSkip(it)) }
            ListDivider()
            ListRow(
                "Play next episode",
                subtitle = "Asks if you're still watching after 3",
                trailing = {
                    ArclightToggle(settings.playsNextEpisode, { onAction(PlaybackSettingsAction.SetPlaysNextEpisode(it)) })
                },
            )
        }
    }
}

@Composable
private fun SkipRow(title: String, mode: SkipMode, skipModes: List<SkipMode>, onSelect: (SkipMode) -> Unit) {
    ListRow(
        title,
        trailing = {
            SegmentedControl(skipModes.map { it to it.label }, mode, onSelect, Modifier.width(SkipControlWidth))
        },
    )
}

private val SkipControlWidth = 196.dp

@Composable
private fun ServerRow(server: ServerSection, onRemove: () -> Unit) {
    ListRow(
        title = server.name,
        subtitle = server.error?.userMessage ?: libraryCount(server.libraries.size),
        leading = { Avatar(server.name, size = 36.dp) },
        trailing = {
            CircleButton(
                ArclightIcons.Trash,
                "Remove ${server.name}",
                onRemove,
                size = 36.dp,
                container = ArclightTheme.colors.raised,
                tint = ArclightTheme.colors.muted,
            )
        },
    )
}

private fun libraryCount(count: Int) = if (count == 1) "1 library" else "$count libraries"
