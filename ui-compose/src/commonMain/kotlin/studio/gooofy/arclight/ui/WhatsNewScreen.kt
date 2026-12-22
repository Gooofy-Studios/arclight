package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.ReleaseNotes
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage

@Composable
fun WhatsNewScreen(onBack: () -> Unit, contentPadding: PaddingValues) {
    SettingsPage(AboutCopy.WHATS_NEW, onBack, contentPadding) {
        ReleaseNotes.releases.forEach { release ->
            SettingsGroup(header = AboutCopy.versionTitle(release.version)) {
                release.changes.forEachIndexed { index, change ->
                    if (index > 0) ListDivider()
                    ListRow(change.title, subtitle = change.detail, showsChevron = false)
                }
            }
        }
    }
}
