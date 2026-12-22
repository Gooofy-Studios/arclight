package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.ArclightLinks
import studio.gooofy.arclight.features.settings.presentation.SettingsCopy
import studio.gooofy.arclight.features.settings.presentation.TraktCopy
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.ui.theme.ArclightIcons

enum class AboutLink { WhatsNew, PlaybackTest, Licenses }

@Composable
fun AboutScreen(
    version: String,
    sendsCrashReports: Boolean,
    onSendCrashReports: (Boolean) -> Unit,
    onOpen: (AboutLink) -> Unit,
    onCopyDiagnostics: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val uriHandler = LocalUriHandler.current
    var hasCopiedDiagnostics by remember { mutableStateOf(false) }
    SettingsPage(AboutCopy.TITLE, onBack, contentPadding) {
        SettingsGroup {
            ListRow(AboutCopy.VERSION, icon = ArclightIcons.Info, value = version, showsChevron = false)
            ListDivider()
            ListRow(AboutCopy.WHATS_NEW, icon = ArclightIcons.List, onClick = { onOpen(AboutLink.WhatsNew) })
            ListDivider()
            ListRow(AboutCopy.HELP, icon = ArclightIcons.Globe, onClick = { uriHandler.openUri(ArclightLinks.HELP) })
            ListDivider()
            ListRow(AboutCopy.FEEDBACK, icon = ArclightIcons.Share, onClick = { uriHandler.openUri(ArclightLinks.FEEDBACK) })
        }
        SettingsGroup(header = AboutCopy.TROUBLESHOOTING) {
            ListRow(AboutCopy.PLAYBACK_TEST, subtitle = AboutCopy.PLAYBACK_TEST_DETAIL, icon = ArclightIcons.Film, onClick = { onOpen(AboutLink.PlaybackTest) })
            ListDivider()
            ListRow(
                AboutCopy.DIAGNOSTICS,
                subtitle = AboutCopy.DIAGNOSTICS_DETAIL,
                icon = ArclightIcons.Copy,
                value = AboutCopy.COPIED.takeIf { hasCopiedDiagnostics },
                showsChevron = false,
                onClick = {
                    onCopyDiagnostics()
                    hasCopiedDiagnostics = true
                },
            )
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
            ListRow(AboutCopy.PRIVACY, onClick = { uriHandler.openUri(ArclightLinks.PRIVACY) })
            ListDivider()
            ListRow(AboutCopy.TERMS, onClick = { uriHandler.openUri(ArclightLinks.TERMS) })
            ListDivider()
            ListRow(AboutCopy.LICENSES, onClick = { onOpen(AboutLink.Licenses) })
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
