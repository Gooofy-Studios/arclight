package studio.gooofy.arclight.android.tv.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.android.deviceFacts
import studio.gooofy.arclight.android.player.rememberDeviceCapabilities
import studio.gooofy.arclight.android.tv.TvHeading
import studio.gooofy.arclight.android.tv.TvPressable
import studio.gooofy.arclight.android.tv.TvSpace
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.entersAt
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.features.account.domain.Account
import studio.gooofy.arclight.features.account.presentation.AccountCopy
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.presentation.Diagnostics
import studio.gooofy.arclight.features.playback.presentation.playbackTest
import studio.gooofy.arclight.features.pro.presentation.ProViewModel
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.presentation.AboutCopy
import studio.gooofy.arclight.features.settings.presentation.AppPlatform
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.features.settings.presentation.OpenSourceLibraries
import studio.gooofy.arclight.features.settings.presentation.ServersCopy
import studio.gooofy.arclight.features.trakt.presentation.TraktCopy
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Serializable private data object ServersPage
@Serializable private data class ServerPage(val sourceId: String)
@Serializable private data object PlaybackPage
@Serializable private data object SubtitlesPage
@Serializable private data object HomePage
@Serializable private data object AddRowPage
@Serializable private data object AppearancePage
@Serializable private data object MotionPage
@Serializable private data object ProfilesPage
@Serializable private data object AccountPage
@Serializable private data object TraktPage
@Serializable private data object AboutPage
@Serializable private data object WhatsNewPage
@Serializable private data object PlaybackTestPage
@Serializable private data object DiagnosticsPage
@Serializable private data object LicensesPage
@Serializable private data class LicensePage(val name: String)

private enum class SettingsTab(val label: String, val icon: ImageVector, val page: Any) {
    Servers(ServersCopy.TITLE, ArclightIcons.Server, ServersPage),
    Playback("Playback", ArclightIcons.Play, PlaybackPage),
    Subtitles("Subtitles", ArclightIcons.Cc, SubtitlesPage),
    Home("Home screen", ArclightIcons.Layout, HomePage),
    Appearance("Appearance", ArclightIcons.Palette, AppearancePage),
    Motion("Motion and effects", ArclightIcons.Sparkle, MotionPage),
    Profiles("Profiles", ArclightIcons.Users, ProfilesPage),
    Account(AccountCopy.TITLE, ArclightIcons.Key, AccountPage),
    Trakt(TraktCopy.TITLE, ArclightIcons.Trakt, TraktPage),
    About(AboutCopy.TITLE, ArclightIcons.Info, AboutPage),
}

private val MenuTop = 75.dp
private val MenuWidth = 240.dp
private val MenuRowHeight = 41.dp
private val PaneStart = 336.dp
private val PaneEnd = 34.dp
private const val SELECTED_ALPHA = 0.1f

class TvSettingsExits(
    val addSource: () -> Unit,
    val editProfile: (profile: ProfileTile?, isLocked: Boolean) -> Unit,
    val switchProfile: () -> Unit,
    val openPaywall: () -> Unit,
)

@Composable
fun TvSettingsScreen(home: HomeViewModel, appearance: AppearanceViewModel, profiles: ProfilesViewModel, exits: TvSettingsExits, onOwnsBack: (Boolean) -> Unit) {
    val nav = rememberNavController()
    val paneEntry = rememberEntry()
    val menuEntry = rememberEntry()
    var selected by rememberSaveable { mutableStateOf(SettingsTab.Servers) }
    var wasInside by rememberSaveable { mutableStateOf(false) }
    val pane = remember { TvSettingsPane().apply { isInside = wasInside } }
    LaunchedEffect(Unit) { if (!pane.isInside) menuEntry.requestFocus() }
    LaunchedEffect(pane.isInside) {
        wasInside = pane.isInside
        onOwnsBack(pane.isInside)
    }
    DisposableEffect(Unit) { onDispose { onOwnsBack(false) } }
    BackHandler(enabled = pane.isInside) { if (nav.previousBackStackEntry == null) menuEntry.requestFocus() else nav.popBackStack() }
    Box(Modifier.fillMaxSize().focusProperties { onEnter = { if (!pane.isInside || !paneEntry.requestFocus()) menuEntry.requestFocus() } }.focusGroup()) {
        TvHeading("Settings", null, Modifier.padding(start = TvSpace.content, top = TvSpace.top))
        SettingsMenu(selected, menuEntry, paneEntry, onEnter = { pane.isInside = false }) { tab ->
            if (tab != selected || nav.previousBackStackEntry != null) nav.navigate(tab.page) { popUpTo(nav.graph.id) { inclusive = true } }
            selected = tab
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = PaneStart, end = PaneEnd)
                .focusRequester(paneEntry)
                .onFocusChanged { if (it.hasFocus) pane.isInside = true }
                .focusGroup(),
        ) {
            CompositionLocalProvider(LocalTvSettingsPane provides pane) {
                NavHost(nav, startDestination = remember { selected.page }, enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None }) {
                    settingsPages(nav, home, appearance, profiles, exits)
                }
            }
        }
    }
}

@Composable
private fun SettingsMenu(selected: SettingsTab, entry: FocusRequester, pane: FocusRequester, onEnter: () -> Unit, onSelect: (SettingsTab) -> Unit) {
    val colors = ArclightTheme.colors
    Column(
        Modifier
            .padding(start = TvSpace.content, top = MenuTop)
            .width(MenuWidth)
            .background(colors.surface, RoundedCornerShape(ArclightRadius.m))
            .onFocusChanged { if (it.hasFocus) onEnter() }
            .focusProperties { this.onEnter = { entry.requestFocus() } }
            .focusGroup()
            .padding(6.dp),
    ) {
        SettingsTab.entries.forEach { tab ->
            TvPressable(
                { pane.requestFocus() },
                ArclightRadius.s,
                Modifier.fillMaxWidth().height(MenuRowHeight).entersAt(entry, tab == selected).focusProperties { right = pane }.onFocusChanged { if (it.isFocused) onSelect(tab) },
                container = if (tab == selected) colors.text.copy(alpha = SELECTED_ALPHA) else Color.Transparent,
                contentAlignment = Alignment.CenterStart,
            ) { isFocused ->
                val tint = if (isFocused) colors.onAccent else colors.text
                Row(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
                    Icon(tab.icon, contentDescription = null, Modifier.size(15.dp), tint = if (isFocused) tint else colors.muted)
                    Text(tab.label, style = TvText.control, color = tint, maxLines = 1)
                }
            }
        }
    }
}

private fun NavGraphBuilder.settingsPages(nav: NavController, home: HomeViewModel, appearance: AppearanceViewModel, profiles: ProfilesViewModel, exits: TvSettingsExits) {
    composable<ServersPage> {
        val account: AccountViewModel = koinViewModel()
        val state by account.state.collectAsStateWithLifecycle()
        TvServersSettings(home, koinViewModel(), state.syncsServers, exits.addSource) { nav.navigate(ServerPage(it)) }
    }
    composable<ServerPage> { entry ->
        TvServerSettings(home, koinViewModel { parametersOf(entry.toRoute<ServerPage>().sourceId) }) { nav.popBackStack() }
    }
    composable<PlaybackPage> {
        val preferences: PlaybackPreferences = koinInject()
        val output by preferences.tvOutput.collectAsStateWithLifecycle()
        TvPlaybackSettings(koinViewModel(), output, preferences::setTvOutput)
    }
    composable<SubtitlesPage> { TvSubtitleSettings(koinViewModel()) }
    composable<HomePage> { TvHomeSettings(koinViewModel(), appearance) { nav.navigate(AddRowPage) } }
    composable<AddRowPage> { TvAddHomeRow(koinViewModel()) { nav.popBackStack() } }
    composable<AppearancePage> { TvAppearanceSettings(appearance) }
    composable<MotionPage> { TvMotionSettings(appearance) }
    composable<ProfilesPage> {
        val state by profiles.state.collectAsStateWithLifecycle()
        TvProfileSettings(state, { exits.editProfile(it, it.hasPin && it.id != state.active?.id) }, { exits.editProfile(null, false) }, exits.switchProfile)
    }
    composable<AccountPage> {
        val pro: ProViewModel = koinViewModel()
        val state by pro.state.collectAsStateWithLifecycle()
        TvAccountSettings(koinViewModel(), state, exits.openPaywall)
    }
    composable<TraktPage> { TvTraktSettings(koinViewModel()) }
    aboutPages(nav)
}

private fun NavGraphBuilder.aboutPages(nav: NavController) {
    composable<AboutPage> { TvAboutSettings { nav.navigate(it.page) } }
    composable<WhatsNewPage> { TvWhatsNew() }
    composable<PlaybackTestPage> {
        val capabilities = rememberDeviceCapabilities()
        TvPlaybackTest(remember(capabilities) { playbackTest(capabilities) })
    }
    composable<DiagnosticsPage> { TvDiagnostics(koinInject<Diagnostics>().report(deviceFacts, rememberDeviceCapabilities())) }
    composable<LicensesPage> { TvLicenses { nav.navigate(LicensePage(it.name)) } }
    composable<LicensePage> { entry -> TvLicense(OpenSourceLibraries.named(entry.toRoute<LicensePage>().name, AppPlatform.Android)) }
}

private val TvAboutPage.page: Any
    get() = when (this) {
        TvAboutPage.WhatsNew -> WhatsNewPage
        TvAboutPage.PlaybackTest -> PlaybackTestPage
        TvAboutPage.Diagnostics -> DiagnosticsPage
        TvAboutPage.Licenses -> LicensesPage
    }
