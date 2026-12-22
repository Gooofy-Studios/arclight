package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import studio.gooofy.arclight.features.playback.presentation.PlaybackTestCopy
import studio.gooofy.arclight.features.playback.presentation.PlaybackTestGroup
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun PlaybackTestScreen(groups: List<PlaybackTestGroup>, onBack: () -> Unit, contentPadding: PaddingValues) {
    SettingsPage(AboutCopy.PLAYBACK_TEST, onBack, contentPadding) {
        Text(
            PlaybackTestCopy.NOTE,
            style = ArclightTheme.typography.secondary,
            color = ArclightTheme.colors.muted,
            modifier = Modifier.padding(horizontal = ArclightSpace.xxs),
        )
        groups.forEach { group ->
            SettingsGroup(header = group.title) {
                group.formats.forEachIndexed { index, format ->
                    if (index > 0) ListDivider()
                    ListRow(format.name, subtitle = format.detail, value = format.result, showsChevron = false)
                }
            }
        }
    }
}
