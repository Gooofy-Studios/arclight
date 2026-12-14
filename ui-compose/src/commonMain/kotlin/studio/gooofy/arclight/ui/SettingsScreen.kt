package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.ui.components.Avatar
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

internal val SettingsMaxWidth = 640.dp

@Composable
fun SettingsScreen(
    homeViewModel: HomeViewModel,
    appearance: AppearanceSettings,
    playback: PlaybackSettingsViewModel,
    onOpenAppearance: () -> Unit,
    onOpenAudioLanguage: () -> Unit,
    onAddServer: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by homeViewModel.state.collectAsStateWithLifecycle()
    val audioLanguage by playback.audioLanguage.collectAsStateWithLifecycle()
    val watchedThreshold by playback.watchedThreshold.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle("Settings")
        Column(Modifier.padding(horizontal = ArclightSpace.l)) {
            FieldLabel("Servers")
            ListCard {
                state.servers.forEach { server ->
                    ServerRow(server) { homeViewModel.onAction(HomeAction.RemoveServer(server.sourceId)) }
                    ListDivider()
                }
                ListRow("Add a server", icon = ArclightIcons.Plus, onClick = onAddServer)
            }
        }
        ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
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
            }
        }
    }
}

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
