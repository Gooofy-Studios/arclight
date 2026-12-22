package studio.gooofy.arclight.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.OpenSourceLibrary
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun LicensesScreen(libraries: List<OpenSourceLibrary>, onOpen: (OpenSourceLibrary) -> Unit, onBack: () -> Unit, contentPadding: PaddingValues) {
    SettingsPage(AboutCopy.LICENSES, onBack, contentPadding) {
        SettingsGroup {
            libraries.forEachIndexed { index, library ->
                if (index > 0) ListDivider()
                ListRow(library.name, subtitle = library.license.title, onClick = { onOpen(library) })
            }
        }
    }
}

@Composable
fun LicenseScreen(library: OpenSourceLibrary, licenseText: String, onBack: () -> Unit, contentPadding: PaddingValues) {
    val uriHandler = LocalUriHandler.current
    SettingsPage(library.name, onBack, contentPadding) {
        SelectionContainer {
            Text(
                library.fullText(licenseText),
                style = ArclightTheme.typography.secondary,
                color = ArclightTheme.colors.muted,
                modifier = Modifier.padding(horizontal = ArclightSpace.xxs),
            )
        }
        Text(
            AboutCopy.SOURCE_CODE,
            style = ArclightTheme.typography.bodyStrong,
            color = ArclightTheme.colors.accent,
            modifier = Modifier.clickable(role = Role.Button) { uriHandler.openUri(library.source) }.padding(horizontal = ArclightSpace.xxs),
        )
    }
}
