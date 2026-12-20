package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.domain.SkipMode
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsAction
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsEffect
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.PickerOption
import studio.gooofy.arclight.ui.components.PickerSheet
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.ToggleRow

private const val WATCHED_AT_TITLE = "Mark as watched at"

@Composable
fun PlaybackSettingsScreen(
    playback: PlaybackSettingsViewModel,
    convertsProfileSeven: Boolean,
    onBack: () -> Unit,
    onOpenAudioLanguage: () -> Unit,
    onOpenPaywall: () -> Unit,
    contentPadding: PaddingValues,
) {
    val audioLanguage by playback.audioLanguage.collectAsStateWithLifecycle()
    val watchedThreshold by playback.watchedThreshold.collectAsStateWithLifecycle()
    val prefersHdr10 by playback.prefersHdr10.collectAsStateWithLifecycle()
    val downloadsWholeVideo by playback.downloadsWholeVideo.collectAsStateWithLifecycle()
    val warnsAwayFromServer by playback.warnsAwayFromServer.collectAsStateWithLifecycle()
    val playsTrailersInApp by playback.playsTrailersInApp.collectAsStateWithLifecycle()
    val autoRotates by playback.autoRotates.collectAsStateWithLifecycle()
    val episodes by playback.episodes.collectAsStateWithLifecycle()
    var picksWatchedAt by remember { mutableStateOf(false) }
    val act = playback::onAction
    LaunchedEffect(playback) {
        playback.effects.collect { if (it == PlaybackSettingsEffect.ShowPaywall) onOpenPaywall() }
    }
    SettingsPage("Playback", onBack, contentPadding) {
        SettingsGroup(header = "Language") {
            ListRow("Audio", value = audioLanguage.label, onClick = onOpenAudioLanguage)
        }
        if (convertsProfileSeven) {
            SettingsGroup(header = "Picture") {
                ToggleRow(
                    "Prefer HDR10 for converted Dolby Vision",
                    prefersHdr10,
                    { act(PlaybackSettingsAction.SetPrefersHdr10(it)) },
                    subtitle = "Some profile 7 files look better this way",
                )
            }
        }
        SettingsGroup(header = "Episodes") {
            SkipRow("Skip intro", episodes.introSkip, playback.skipModes) { act(PlaybackSettingsAction.SelectIntroSkip(it)) }
            ListDivider()
            SkipRow("Skip credits", episodes.creditsSkip, playback.skipModes) { act(PlaybackSettingsAction.SelectCreditsSkip(it)) }
            ListDivider()
            ToggleRow(
                "Play next episode",
                episodes.playsNextEpisode,
                { act(PlaybackSettingsAction.SetPlaysNextEpisode(it)) },
                subtitle = "Asks if you're still watching after 3",
            )
        }
        SettingsGroup {
            ListRow(WATCHED_AT_TITLE, value = watchedThreshold.label, onClick = { picksWatchedAt = true })
            ListDivider()
            ToggleRow(
                "Auto-rotate player",
                autoRotates,
                { act(PlaybackSettingsAction.SetAutoRotates(it)) },
                subtitle = "Turns the video with your device. When off, tap the rotate button that appears when you turn your device.",
            )
        }
        SettingsGroup {
            ToggleRow(
                "Preload whole video",
                downloadsWholeVideo,
                { act(PlaybackSettingsAction.SetDownloadsWholeVideo(it)) },
                subtitle = "Makes skipping instant on your home network. Cleared when you close the player.",
            )
            ListDivider()
            ToggleRow(
                "Warn when away from your server",
                warnsAwayFromServer,
                { act(PlaybackSettingsAction.SetWarnsAwayFromServer(it)) },
                subtitle = "Asks before a video plays over the internet.",
            )
            ListDivider()
            ToggleRow(
                "Play trailers in Arclight",
                playsTrailersInApp,
                { act(PlaybackSettingsAction.SetPlaysTrailersInApp(it)) },
                subtitle = "When off, trailers open in the YouTube app or your browser.",
            )
        }
    }
    if (picksWatchedAt) {
        val thresholds = playback.watchedThresholds
        PickerSheet(
            WATCHED_AT_TITLE,
            thresholds.map { PickerOption(it.label, isSelected = it == watchedThreshold) },
            onDismiss = { picksWatchedAt = false },
        ) { index ->
            act(PlaybackSettingsAction.SelectWatchedThreshold(thresholds[index]))
            picksWatchedAt = false
        }
    }
}

@Composable
private fun SkipRow(title: String, mode: SkipMode, skipModes: List<SkipMode>, onSelect: (SkipMode) -> Unit) {
    ListRow(
        title,
        showsChevron = false,
        trailing = { SegmentedControl(skipModes.map { it to it.label }, mode, onSelect, fillsWidth = false, isCompact = true) },
    )
}
