package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.SettingsCopy
import studio.gooofy.arclight.features.settings.presentation.TraktCopy
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun AboutScreen(
    version: String,
    sendsCrashReports: Boolean,
    onSendCrashReports: (Boolean) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    SettingsPage(AboutCopy.TITLE, onBack, contentPadding) {
        SettingsGroup {
            ListRow(AboutCopy.VERSION, icon = ArclightIcons.Info, value = version, showsChevron = false)
            ListDivider()
            SoonRow(AboutCopy.WHATS_NEW, icon = ArclightIcons.List)
            ListDivider()
            SoonRow(AboutCopy.HELP, icon = ArclightIcons.Globe)
            ListDivider()
            SoonRow(AboutCopy.FEEDBACK, icon = ArclightIcons.Share)
        }
        SettingsGroup(header = AboutCopy.TROUBLESHOOTING) {
            SoonRow(AboutCopy.PLAYBACK_TEST, subtitle = AboutCopy.PLAYBACK_TEST_DETAIL, icon = ArclightIcons.Film)
            ListDivider()
            SoonRow(AboutCopy.DIAGNOSTICS, subtitle = AboutCopy.DIAGNOSTICS_DETAIL, icon = ArclightIcons.Copy)
            ListDivider()
            ToggleRow(
                AboutCopy.CRASH_REPORTS,
                sendsCrashReports,
                onSendCrashReports,
                subtitle = AboutCopy.CRASH_REPORTS_DETAIL,
                icon = ArclightIcons.Info,
            )
        }
        SettingsGroup {
            SoonRow(AboutCopy.PRIVACY)
            ListDivider()
            SoonRow(AboutCopy.TERMS)
            ListDivider()
            SoonRow(AboutCopy.LICENSES)
        }
    }
}

@Composable
fun TraktScreen(onBack: () -> Unit, contentPadding: PaddingValues) {
    SettingsPage(TraktCopy.TITLE, onBack, contentPadding) {
        SettingsGroup(footer = TraktCopy.SUMMARY) {
            SoonRow(TraktCopy.TITLE, icon = ArclightIcons.Trakt)
        }
    }
}

@Composable
private fun SoonRow(title: String, subtitle: String? = null, icon: ImageVector? = null) {
    ListRow(title, subtitle = subtitle, icon = icon, value = SettingsCopy.COMING_SOON, showsChevron = false)
}
