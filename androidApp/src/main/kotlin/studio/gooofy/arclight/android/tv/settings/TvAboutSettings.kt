package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import studio.gooofy.arclight.android.CrashReports
import studio.gooofy.arclight.android.deviceFacts
import studio.gooofy.arclight.android.tv.TvSpace
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.entersAt
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.features.playback.presentation.Diagnostics
import studio.gooofy.arclight.features.playback.presentation.PlaybackTestGroup
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.AppPlatform
import studio.gooofy.arclight.features.settings.presentation.ArclightLinks
import studio.gooofy.arclight.features.settings.presentation.OpenSourceLibraries
import studio.gooofy.arclight.features.settings.presentation.OpenSourceLibrary
import studio.gooofy.arclight.features.settings.presentation.ReleaseNotes
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

enum class TvAboutPage { WhatsNew, PlaybackTest, Diagnostics, Licenses }

private const val SCROLL_SHARE = 0.6f

@Composable
fun TvAboutSettings(onOpen: (TvAboutPage) -> Unit) {
    val context = LocalContext.current
    var sendsCrashReports by remember { mutableStateOf(CrashReports.areOn(context)) }
    SettingsPage(AboutCopy.TITLE) {
        SettingsGroup {
            SettingRow(AboutCopy.WHATS_NEW, { onOpen(TvAboutPage.WhatsNew) }, subtitle = "${AboutCopy.VERSION} ${deviceFacts.appVersion}", icon = ArclightIcons.List, opens = true)
            LinkRow(AboutCopy.HELP, ArclightLinks.HELP, icon = ArclightIcons.Globe)
            LinkRow(AboutCopy.FEEDBACK, ArclightLinks.FEEDBACK, icon = ArclightIcons.Share)
        }
        SettingsGroup(AboutCopy.TROUBLESHOOTING) {
            SettingRow(AboutCopy.PLAYBACK_TEST, { onOpen(TvAboutPage.PlaybackTest) }, subtitle = "Checks what this TV can play directly", icon = ArclightIcons.Film, opens = true)
            SettingRow(DIAGNOSTICS_TITLE, { onOpen(TvAboutPage.Diagnostics) }, subtitle = AboutCopy.DIAGNOSTICS_DETAIL, icon = ArclightIcons.Info, opens = true)
            SwitchRow(AboutCopy.CRASH_REPORTS, sendsCrashReports, {
                sendsCrashReports = it
                CrashReports.turn(context, on = it)
            }, AboutCopy.CRASH_REPORTS_DETAIL, ArclightIcons.Info)
        }
        SettingsGroup {
            LinkRow(AboutCopy.PRIVACY, ArclightLinks.PRIVACY)
            LinkRow(AboutCopy.TERMS, ArclightLinks.TERMS)
            SettingRow(AboutCopy.LICENSES, { onOpen(TvAboutPage.Licenses) }, opens = true)
        }
    }
}

@Composable
fun TvWhatsNew() {
    SettingsPage(AboutCopy.WHATS_NEW) {
        ReleaseNotes.releases.forEach { release ->
            SettingsGroup(AboutCopy.versionTitle(release.version)) {
                release.changes.forEachIndexed { index, change -> SettingRow(change.title, subtitle = change.detail, focusKey = "${release.version} $index") }
            }
        }
    }
}

@Composable
fun TvPlaybackTest(groups: List<PlaybackTestGroup>) {
    SettingsPage(AboutCopy.PLAYBACK_TEST) {
        groups.forEach { group ->
            SettingsGroup(group.title) {
                group.formats.forEach { format -> SettingRow(format.name, subtitle = format.detail, value = format.result, focusKey = "${group.title} ${format.name}") }
            }
        }
    }
}

@Composable
fun TvLicenses(onOpen: (OpenSourceLibrary) -> Unit) {
    SettingsPage(AboutCopy.LICENSES) {
        SettingsGroup {
            OpenSourceLibraries.on(AppPlatform.Android).forEach { library -> SettingRow(library.name, { onOpen(library) }, subtitle = library.license.title, opens = true) }
        }
    }
}

@Composable
fun TvLicense(library: OpenSourceLibrary) {
    val assets = LocalContext.current.assets
    val text = remember(library) { library.fullText(assets.open("${library.license.file}.txt").bufferedReader().use { it.readText() }) }
    TextPage(library.name, "${AboutCopy.SOURCE_CODE}: ${library.source}\n\n$text")
}

@Composable
fun TvDiagnostics(report: String) = TextPage(DIAGNOSTICS_TITLE, "Take a photo of this page if we ask for it in a bug report.\n\n$report")

@Composable
private fun TextPage(title: String, text: String) {
    val pane = LocalTvSettingsPane.current
    val entry = rememberEntry()
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { if (pane.isInside) entry.requestFocus() }
    Column(Modifier.fillMaxSize().padding(horizontal = TvSpace.ring)) {
        Text(title, Modifier.padding(top = 31.dp, bottom = 14.dp), style = TvText.episode)
        Text(
            text,
            Modifier
                .fillMaxSize()
                .entersAt(entry)
                .onKeyEvent { event ->
                    val direction = when (event.key) {
                        Key.DirectionDown -> 1
                        Key.DirectionUp -> -1
                        else -> return@onKeyEvent false
                    }
                    if (event.type == KeyEventType.KeyDown) scope.launch { scroll.animateScrollBy(direction * scroll.viewportSize * SCROLL_SHARE) }
                    true
                }
                .focusable()
                .verticalScroll(scroll)
                .padding(bottom = TvSpace.top),
            style = TvText.detail,
            color = ArclightTheme.colors.muted,
        )
    }
}

private const val DIAGNOSTICS_TITLE = "Diagnostics"
