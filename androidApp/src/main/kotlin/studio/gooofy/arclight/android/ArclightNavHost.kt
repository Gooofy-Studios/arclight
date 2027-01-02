package studio.gooofy.arclight.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.android.player.PlayerScreen
import studio.gooofy.arclight.android.player.rememberDeviceCapabilities
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemSort
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SortField
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.PlaybackStart
import studio.gooofy.arclight.core.player.TrackSelection
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.cast.data.CastReceiverHost
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.presentation.CollectionAction
import studio.gooofy.arclight.features.library.presentation.CollectionViewModel
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeGreeting
import studio.gooofy.arclight.features.library.presentation.HomeSeeAll
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.LibraryTabAction
import studio.gooofy.arclight.features.library.presentation.LibraryTabViewModel
import studio.gooofy.arclight.features.library.presentation.PersonViewModel
import studio.gooofy.arclight.features.library.presentation.PlaylistAction
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.playback.presentation.DeviceFacts
import studio.gooofy.arclight.features.playback.presentation.Diagnostics
import studio.gooofy.arclight.features.playback.presentation.MediaInfoViewModel
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.playback.presentation.playbackTest
import studio.gooofy.arclight.features.pro.presentation.ProViewModel
import studio.gooofy.arclight.features.profiles.presentation.ProfilesAction
import studio.gooofy.arclight.features.profiles.presentation.ProfilesEffect
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel
import studio.gooofy.arclight.features.settings.presentation.AppPlatform
import studio.gooofy.arclight.features.settings.presentation.AppShortcut
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.features.settings.presentation.OpenSourceLibraries
import studio.gooofy.arclight.ui.AboutLink
import studio.gooofy.arclight.ui.AboutScreen
import studio.gooofy.arclight.ui.AccountScreen
import studio.gooofy.arclight.features.trakt.presentation.TraktViewModel
import studio.gooofy.arclight.ui.AddHomeRowScreen
import studio.gooofy.arclight.ui.AddServerScreen
import studio.gooofy.arclight.ui.WelcomeScreen
import studio.gooofy.arclight.ui.AppearanceScreen
import studio.gooofy.arclight.ui.AudioLanguageScreen
import studio.gooofy.arclight.ui.BrowseScreen
import studio.gooofy.arclight.ui.CollectionScreen
import studio.gooofy.arclight.ui.ControlsScreen
import studio.gooofy.arclight.ui.DetailScreen
import studio.gooofy.arclight.ui.EditProfileScreen
import studio.gooofy.arclight.ui.FavoritesScreen
import studio.gooofy.arclight.ui.SubtitleLanguageScreen
import studio.gooofy.arclight.ui.TitleListScreen
import studio.gooofy.arclight.ui.HomeLayoutScreen
import studio.gooofy.arclight.ui.HomeScreen
import studio.gooofy.arclight.ui.ItemMenuHost
import studio.gooofy.arclight.ui.LibraryScreen
import studio.gooofy.arclight.ui.LicenseScreen
import studio.gooofy.arclight.ui.LicensesScreen
import studio.gooofy.arclight.ui.ManageProfilesScreen
import studio.gooofy.arclight.ui.MediaInfoScreen
import studio.gooofy.arclight.ui.MotionSettingsScreen
import studio.gooofy.arclight.ui.PaywallScreen
import studio.gooofy.arclight.ui.PersonScreen
import studio.gooofy.arclight.ui.PinScreen
import studio.gooofy.arclight.ui.PlaybackSettingsScreen
import studio.gooofy.arclight.ui.PlayerSettingsScreen
import studio.gooofy.arclight.ui.PlaybackTestScreen
import studio.gooofy.arclight.ui.PlaylistScreen
import studio.gooofy.arclight.ui.ProfilePickerScreen
import studio.gooofy.arclight.ui.SearchCallbacks
import studio.gooofy.arclight.ui.SearchScreen
import studio.gooofy.arclight.ui.ServerScreen
import studio.gooofy.arclight.ui.ServersScreen
import studio.gooofy.arclight.ui.SettingsLink
import studio.gooofy.arclight.ui.SettingsScreen
import studio.gooofy.arclight.ui.SubtitleSettingsScreen
import studio.gooofy.arclight.ui.WhatsNewScreen
import studio.gooofy.arclight.ui.components.DenBackground
import studio.gooofy.arclight.ui.components.GlitchArrival
import studio.gooofy.arclight.ui.components.LocalAppearance
import studio.gooofy.arclight.ui.components.LocalGoHome
import studio.gooofy.arclight.ui.components.LocalIsInSettingsPane
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.LocalSearchFocus
import studio.gooofy.arclight.ui.components.LocalShowsBackButton
import studio.gooofy.arclight.ui.components.LocalTabReselects
import studio.gooofy.arclight.ui.components.LocalTitleZoom
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.ProvideWindowLayout
import studio.gooofy.arclight.ui.components.SearchFocus
import studio.gooofy.arclight.ui.components.TabletInset
import studio.gooofy.arclight.ui.components.TitleZoom
import studio.gooofy.arclight.ui.components.WindowLayout
import studio.gooofy.arclight.ui.components.WindowTier
import studio.gooofy.arclight.ui.components.WithoutGlitches
import studio.gooofy.arclight.ui.theme.ArclightDarkTheme
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Serializable private data object HomeRoute
@Serializable private data object LibraryRoute
@Serializable private data object SearchRoute
@Serializable private data object SettingsRoute
@Serializable private data object AppearanceRoute
@Serializable private data object MotionSettingsRoute
@Serializable private data object HomeLayoutRoute
@Serializable private data object AddHomeRowRoute
@Serializable private data object AudioLanguageRoute
@Serializable private data object SubtitleLanguageRoute
@Serializable private data object PlayerSettingsRoute
@Serializable private data object ServersRoute
@Serializable private data class ServerRoute(val sourceId: String)
@Serializable private data object PlaybackSettingsRoute
@Serializable private data object SubtitleSettingsRoute
@Serializable private data object TraktRoute
@Serializable private data object AboutRoute
@Serializable private data object WhatsNewRoute
@Serializable private data object ControlsRoute
@Serializable private data object PlaybackTestRoute
@Serializable private data object LicensesRoute
@Serializable private data class LicenseRoute(val name: String)
@Serializable private data object WelcomeRoute
@Serializable private data object AddServerRoute
@Serializable private data object PaywallRoute
@Serializable private data object AccountRoute
@Serializable private data object ProfilePickerRoute
@Serializable private data object ManageProfilesRoute
@Serializable private data class EditProfileRoute(val profileId: String?)
@Serializable private data class PinRoute(val profileId: String, val opensEditor: Boolean)
@Serializable
internal data class BrowseRoute(
    val sourceIds: List<String>,
    val parentIds: List<String>,
    val itemTypes: List<String>,
    val title: String,
    val sortField: String? = null,
    val sortsDescending: Boolean = false,
    val filters: String? = null,
    val fixedGenres: List<String> = emptyList(),
) {
    constructor(target: BrowseTarget, title: String) : this(
        target.sources.map { it.sourceId.value },
        target.sources.map { it.parentId.value },
        target.itemTypes.map { it.name },
        title,
        target.defaultSort?.field?.name,
        target.defaultSort?.descending ?: false,
        target.filters.takeUnless { it.isEmpty }?.let(Json::encodeToString),
        target.fixedGenres.toList(),
    )

    val target: BrowseTarget
        get() = BrowseTarget(
            sourceIds.zip(parentIds) { sourceId, parentId -> BrowseSource(SourceId(sourceId), ItemId(parentId)) },
            itemTypes.mapTo(mutableSetOf(), MediaItemType::valueOf),
            sortField?.let { ItemSort(SortField.valueOf(it), sortsDescending) },
            filters?.let { Json.decodeFromString<ItemFilters>(it) } ?: ItemFilters(),
            fixedGenres.toSet(),
        )
}
@Serializable internal data class DetailRoute(val sourceId: String, val itemId: String)
@Serializable internal data class CollectionRoute(val sourceId: String, val itemId: String)
@Serializable internal data class PersonRoute(val sourceId: String, val personId: String)
@Serializable private data class TrailerRoute(val videoId: String)
@Serializable private data class TitleListRoute(val listId: String, val title: String)
@Serializable private data object FavoritesRoute
@Serializable internal data class PlaylistRoute(val sourceId: String, val itemId: String, val title: String)
@Serializable private data class MediaInfoRoute(val sourceId: String, val itemId: String, val versionId: String?)

@Serializable
internal data class PlayerRoute(
    val sourceId: String,
    val itemId: String,
    val versionId: String? = null,
    val audioStreamIndex: Int? = null,
    val subtitleStreamIndex: Int? = null,
    val fromBeginning: Boolean = false,
    val isExtra: Boolean = false,
    val playlistId: String? = null,
    val positionSeconds: Double? = null,
    val isCast: Boolean = false,
    val savesHistory: Boolean = true,
) {
    val start: PlaybackStart
        get() = PlaybackStart(
            selection = versionId?.let { TrackSelection(VersionId(it), audioStreamIndex, subtitleStreamIndex) },
            fromBeginning = fromBeginning,
            isExtra = isExtra,
            playlistId = playlistId?.let(::ItemId),
            positionSeconds = positionSeconds,
            isCast = isCast,
            savesHistory = savesHistory,
        )

    companion object {
        fun of(sourceId: String, itemId: String, start: PlaybackStart) = PlayerRoute(
            sourceId,
            itemId,
            versionId = start.selection?.versionId?.value,
            audioStreamIndex = start.selection?.audioStreamIndex,
            subtitleStreamIndex = start.selection?.subtitleStreamIndex,
            fromBeginning = start.fromBeginning,
            isExtra = start.isExtra,
            playlistId = start.playlistId?.value,
            positionSeconds = start.positionSeconds,
            isCast = start.isCast,
            savesHistory = start.savesHistory,
        )
    }
}

internal const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions?package=com.gooofystudios.arclight"

@Composable
fun ArclightNavHost(appearance: AppearanceViewModel) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val currentTab = entry?.destination?.tab()
    val pro: ProViewModel = koinViewModel()
    val profiles: ProfilesViewModel = koinViewModel()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    val appearanceSettings by appearance.state.collectAsStateWithLifecycle()
    val titleZoom = remember { TitleZoom() }
    val shellTransitions = remember { NavTransitions(titleZoom, { it.opensTitle() }) { isTabSwitch() || involvesPlayer() } }
    SideEffect { titleZoom.isEnabled = appearanceSettings.zoomsIntoTitles }
    val tabReselects = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val homeRefreshes = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val searchFocus = remember { SearchFocus() }
    var lastTab by rememberSaveable { mutableStateOf(ShellTab.Home) }
    SideEffect { currentTab?.let { lastTab = it } }

    val goHome = remember(entry) { { navController.goHome() }.takeIf { entry != null && navController.canGoHome() } }

    fun openTab(tab: ShellTab) {
        when (tab) {
            currentTab -> tabReselects.tryEmit(Unit)
            lastTab -> navController.popBackStack(tab.route, inclusive = false)
            else -> navController.selectTab(tab)
        }
    }

    AppShortcuts(
        isAvailable = { shortcut ->
            when (shortcut) {
                AppShortcut.Refresh -> currentTab == ShellTab.Home
                AppShortcut.Settings -> !profilesState.isKid && entry?.destination?.coversApp() == false
                else -> entry?.destination?.coversApp() == false
            }
        },
        onShortcut = { shortcut ->
            when (shortcut) {
                AppShortcut.Home -> openTab(ShellTab.Home)
                AppShortcut.Library -> openTab(ShellTab.Library)
                AppShortcut.Search -> openTab(ShellTab.Search)
                AppShortcut.Settings -> openTab(ShellTab.Settings)
                AppShortcut.Find -> {
                    if (currentTab != ShellTab.Search) openTab(ShellTab.Search)
                    searchFocus.request()
                }
                AppShortcut.Refresh -> homeRefreshes.tryEmit(Unit)
                AppShortcut.Back -> Unit
            }
        },
    )
    ProvideWindowLayout {
        CompositionLocalProvider(LocalTabReselects provides tabReselects, LocalSearchFocus provides searchFocus, LocalAppearance provides appearanceSettings, LocalReducesMotion provides rememberReducesMotion(), LocalTitleZoom provides titleZoom, LocalGoHome provides goHome) {
            val layout = ShellLayout(isWide = LocalWindowLayout.current.isTablet, hasTabBar = currentTab != null)
            DenBackground {
                ItemMenuHost(
                    koinViewModel(),
                    onPlay = { navController.play(it) },
                    onOpen = { navController.open(it) },
                    contentPadding = PaddingValues(bottom = layout.contentPadding().calculateBottomPadding()),
                ) {
                    GlitchArrival(profilesState.active?.id) {
                        NavHost(
                            navController,
                            startDestination = HomeRoute,
                            enterTransition = shellTransitions.enter,
                            exitTransition = shellTransitions.exit,
                            popEnterTransition = shellTransitions.popEnter,
                            popExitTransition = shellTransitions.popExit,
                            predictivePopEnterTransition = shellTransitions.swipeEnter,
                            predictivePopExitTransition = shellTransitions.swipeExit,
                        ) {
                            mainScreen<HomeRoute> { HomeDestination(navController, appearance, pro, profiles, layout, homeRefreshes) }
                            mainScreen<LibraryRoute> { LibraryDestination(navController, appearance, layout) }
                            mainScreen<SearchRoute> {
                                WithoutGlitches {
                                    SearchScreen(
                                        koinViewModel(),
                                        SearchCallbacks(
                                            onOpenItem = { navController.open(it) },
                                            onPlay = { navController.play(it) },
                                            onOpenPerson = { navController.navigate(PersonRoute(it.sourceId.value, it.person.id.value)) },
                                            onBrowse = { navController.navigate(BrowseRoute(it.target, it.name)) },
                                        ),
                                        contentPadding = layout.contentPadding(),
                                    )
                                }
                            }
                            mainScreen<SettingsRoute> { SettingsDestination(navController, appearance, pro, profiles, layout) }
                            screen<ProfilePickerRoute> {
                                val activity = LocalActivity.current
                                BackHandler { activity?.finish() }
                                ProfilePickerScreen(
                                    profilesState,
                                    onChoose = { profiles.onAction(ProfilesAction.Choose(it)) },
                                    onAdd = { navController.navigate(EditProfileRoute(null)) },
                                    onManage = { navController.navigate(ManageProfilesRoute) },
                                    contentPadding = layout.contentPadding(),
                                )
                            }
                            screen<PaywallRoute> { PaywallDestination(navController, pro, layout) }
                            settingsPages(navController, navController, appearance, pro, profiles, layout)
                            screen<WelcomeRoute> { WelcomeDestination(navController, pro, layout) }
                            screen<AddServerRoute> {
                                val context = LocalContext.current
                                AddServerScreen(
                                    koinViewModel(),
                                    onServerAdded = { navController.finishAddingServer() },
                                    onBack = { navController.popBackStack() },
                                    onCopy = { context.copyToClipboard(it) },
                                    contentPadding = layout.contentPadding(),
                                )
                            }
                            screen<BrowseRoute> { entry -> BrowseDestination(entry.toRoute(), navController, appearance, layout) }
                            titleScreen<DetailRoute> { entry -> DetailDestination(entry.toRoute(), navController, appearance, layout) }
                            titleScreen<PlaylistRoute> { entry -> PlaylistDestination(entry.toRoute(), navController, layout) }
                            titleScreen<CollectionRoute> { entry -> CollectionDestination(entry.toRoute(), navController, appearance, layout) }
                            screen<PersonRoute> { entry -> WithoutGlitches { PersonDestination(entry.toRoute(), navController, appearance, layout) } }
                            screen<TrailerRoute> { entry -> TrailerScreen(entry.toRoute<TrailerRoute>().videoId, onClose = { navController.popBackStack() }) }
                            screen<TitleListRoute> { entry -> TitleListDestination(entry.toRoute(), navController, appearance, layout) }
                            screen<FavoritesRoute> { FavoritesDestination(navController, appearance, layout) }
                            screen<MediaInfoRoute> { entry -> MediaInfoDestination(entry.toRoute(), navController, layout) }
                            screen<PlayerRoute> { entry ->
                                val route = entry.toRoute<PlayerRoute>()
                                ArclightDarkTheme {
                                    PlayerScreen(SourceId(route.sourceId), ItemId(route.itemId), route.start, onBack = { navController.popBackStack() })
                                }
                            }
                        }
                        ProfileNavigation(profiles, navController)
                        CastRequests(navController)
                    }
                    currentTab?.let { tab ->
                        ShellTabBar(tab, layout.isWide, showsSettings = !profilesState.isKid) { if (it == tab) tabReselects.tryEmit(Unit) else navController.selectTab(it) }
                    }
                }
                CastSignInOverlay()
            }
        }
    }
}

private fun NavGraphBuilder.settingsPages(
    nav: NavController,
    shell: NavController,
    appearance: AppearanceViewModel,
    pro: ProViewModel,
    profiles: ProfilesViewModel,
    layout: ShellLayout,
) {
    screen<ManageProfilesRoute> {
        val profilesState by profiles.state.collectAsStateWithLifecycle()
        ManageProfilesScreen(
            profilesState,
            onOpen = { tile ->
                val isLocked = tile.hasPin && tile.id != profilesState.active?.id
                nav.navigate(if (isLocked) PinRoute(tile.id, opensEditor = true) else EditProfileRoute(tile.id))
            },
            onAdd = { nav.navigate(EditProfileRoute(null)) },
            onBack = { nav.popBackStack() },
            contentPadding = layout.contentPadding(),
        )
    }
    screen<EditProfileRoute> { entry ->
        val route = entry.toRoute<EditProfileRoute>()
        EditProfileScreen(
            koinViewModel(key = route.profileId ?: "new") { parametersOf(route.profileId) },
            onFinished = { nav.popBackStack() },
            contentPadding = layout.contentPadding(),
        )
    }
    screen<PinRoute> { entry -> PinDestination(entry.toRoute(), nav, profiles, layout) }
    screen<AccountRoute> { AccountDestination(nav, shell, pro, layout) }
    screen<AppearanceRoute> { AppearanceScreen(appearance, onBack = { nav.popBackStack() }, layout.contentPadding()) }
    screen<MotionSettingsRoute> { MotionSettingsScreen(appearance, onBack = { nav.popBackStack() }, layout.contentPadding()) }
    screen<HomeLayoutRoute> {
        HomeLayoutScreen(
            koinViewModel(),
            appearance,
            onBack = { nav.popBackStack() },
            onAddRow = { nav.navigate(AddHomeRowRoute) },
            contentPadding = layout.contentPadding(),
        )
    }
    screen<AddHomeRowRoute> { AddHomeRowScreen(koinViewModel(), onFinished = { nav.popBackStack() }, layout.contentPadding()) }
    screen<AudioLanguageRoute> { AudioLanguageScreen(koinViewModel(), onBack = { nav.popBackStack() }, layout.contentPadding()) }
    screen<SubtitleLanguageRoute> { SubtitleLanguageScreen(koinViewModel(), onBack = { nav.popBackStack() }, layout.contentPadding()) }
    screen<ServersRoute> { ServersDestination(nav, shell, layout) }
    screen<ServerRoute> { entry ->
        ServerScreen(koinViewModel(), koinViewModel { parametersOf(entry.toRoute<ServerRoute>().sourceId) }, onBack = { nav.popBackStack() }, layout.contentPadding())
    }
    screen<PlayerSettingsRoute> { PlayerSettingsScreen(koinViewModel(), onBack = { nav.popBackStack() }, layout.contentPadding()) }
    screen<PlaybackSettingsRoute> {
        PlaybackSettingsScreen(
            koinViewModel(),
            convertsProfileSeven = rememberDeviceCapabilities().convertsProfileSeven,
            onBack = { nav.popBackStack() },
            onOpenAudioLanguage = { nav.navigate(AudioLanguageRoute) },
            onOpenSubtitleLanguage = { nav.navigate(SubtitleLanguageRoute) },
            onOpenPlayerSettings = { nav.navigate(PlayerSettingsRoute) },
            contentPadding = layout.contentPadding(),
        )
    }
    screen<SubtitleSettingsRoute> {
        SubtitleSettingsScreen(
            koinViewModel(),
            onBack = { nav.popBackStack() },
            onOpenLanguage = { nav.navigate(SubtitleLanguageRoute) },
            contentPadding = layout.contentPadding(),
        )
    }
    screen<TraktRoute> {
        TraktDestination(onBack = { nav.popBackStack() }, layout.contentPadding())
    }
    screen<AboutRoute> { AboutDestination(nav, layout) }
    screen<WhatsNewRoute> { WhatsNewScreen(onBack = { nav.popBackStack() }, layout.contentPadding()) }
    screen<ControlsRoute> { ControlsScreen(koinViewModel(), shortcutModifier = "Ctrl+", onBack = { nav.popBackStack() }, layout.contentPadding()) }
    screen<PlaybackTestRoute> {
        val capabilities = rememberDeviceCapabilities()
        PlaybackTestScreen(remember(capabilities) { playbackTest(capabilities) }, onBack = { nav.popBackStack() }, layout.contentPadding())
    }
    screen<LicensesRoute> {
        LicensesScreen(
            OpenSourceLibraries.on(AppPlatform.Android),
            onOpen = { nav.navigate(LicenseRoute(it.name)) },
            onBack = { nav.popBackStack() },
            contentPadding = layout.contentPadding(),
        )
    }
    screen<LicenseRoute> { entry ->
        val library = OpenSourceLibraries.named(entry.toRoute<LicenseRoute>().name, AppPlatform.Android)
        val assets = LocalContext.current.assets
        val text = remember(library) { assets.open("${library.license.file}.txt").bufferedReader().use { it.readText() } }
        LicenseScreen(library, text, onBack = { nav.popBackStack() }, layout.contentPadding())
    }
}

@Composable
private fun AboutDestination(navController: NavController, layout: ShellLayout) {
    val context = LocalContext.current
    val diagnostics: Diagnostics = koinInject()
    val capabilities = rememberDeviceCapabilities()
    var sendsCrashReports by remember { mutableStateOf(CrashReports.areOn(context)) }
    AboutScreen(
        version = deviceFacts.appVersion,
        sendsCrashReports = sendsCrashReports,
        onSendCrashReports = {
            sendsCrashReports = it
            CrashReports.turn(context, on = it)
        },
        onOpen = { navController.navigate(it.route) },
        onCopyDiagnostics = { context.copyToClipboard(diagnostics.report(deviceFacts, capabilities)) },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

private val AboutLink.route: Any
    get() = when (this) {
        AboutLink.WhatsNew -> WhatsNewRoute
        AboutLink.Controls -> ControlsRoute
        AboutLink.PlaybackTest -> PlaybackTestRoute
        AboutLink.Licenses -> LicensesRoute
    }

internal val deviceFacts = DeviceFacts(
    appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
    model = "${Build.MANUFACTURER} ${Build.MODEL}",
    system = "Android ${Build.VERSION.RELEASE}",
)

@Composable
internal fun CastRequests(navController: NavController) {
    val receiver: CastReceiverHost = koinInject()
    LaunchedEffect(receiver) {
        receiver.requests.collect { request ->
            navController.navigate(PlayerRoute.of(request.sourceId, request.itemId, request.start)) {
                popUpTo<PlayerRoute> { inclusive = true }
            }
        }
    }
}

data class ShellLayout(val isWide: Boolean, val hasTabBar: Boolean, val isPane: Boolean = false) {
    @Composable
    fun contentPadding(): PaddingValues {
        if (isPane) return PaddingValues(bottom = ContentInset)
        val safe = WindowInsets.safeDrawing.asPaddingValues()
        val tabBarSpace = if (hasTabBar) TabBarClearance else 0.dp
        return PaddingValues(
            top = safe.calculateTopPadding() + ContentInset,
            bottom = safe.calculateBottomPadding() + tabBarSpace + ContentInset,
        )
    }

    private companion object {
        val TabBarClearance = 84.dp
        val ContentInset = 16.dp
    }
}

@Composable
private fun HomeDestination(navController: NavController, appearance: AppearanceViewModel, pro: ProViewModel, profiles: ProfilesViewModel, layout: ShellLayout, refreshes: Flow<Unit>) {
    val viewModel: HomeViewModel = koinViewModel()
    LaunchedEffect(refreshes) { refreshes.collect { viewModel.onAction(HomeAction.Refresh) } }
    val proState by pro.state.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by appearance.state.collectAsStateWithLifecycle()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    var hasResumed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.hasServers) {
        if (!state.hasServers && profilesState.isMainActive) navController.navigate(WelcomeRoute) { launchSingleTop = true }
    }
    LifecycleResumeEffect(Unit) {
        if (hasResumed) viewModel.onAction(HomeAction.Refresh)
        hasResumed = true
        onPauseOrDispose {}
    }
    HomeScreen(
        viewModel,
        greeting = HomeGreeting.forHour(LocalTime.now().hour),
        showsMediaBadges = settings.showsMediaBadges,
        isCarouselOn = settings.showsCarousel,
        carouselResumes = settings.carouselResumes,
        resumeCardsPlay = settings.resumeCardsPlay,
        tintsPage = settings.tintsHome,
        onOpenItem = { navController.open(it) },
        onPlayItem = { navController.play(it) },
        contentPadding = layout.contentPadding(),
        showsWordmark = true,
        profile = profilesState.active,
        onProfiles = {
            if (profilesState.hasProfiles) profiles.onAction(ProfilesAction.ShowPicker) else navController.navigate(ManageProfilesRoute)
        },
        onEditHome = { navController.navigate(HomeLayoutRoute) },
        onSeeAll = { navController.seeAll(it) },
    )
}

@Composable
private fun LibraryDestination(navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    val viewModel: LibraryTabViewModel = koinViewModel()
    var hasResumed by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (hasResumed) viewModel.onAction(LibraryTabAction.Refresh)
        hasResumed = true
        onPauseOrDispose {}
    }
    LibraryScreen(
        viewModel,
        browseViewModel = { segment -> koinViewModel(key = segment.toString()) { parametersOf(segment.target) } },
        showsMediaBadges = settings.showsMediaBadges,
        onOpenItem = { navController.open(it) },
        contentPadding = layout.contentPadding(),
        onOpenFavorites = { navController.navigate(FavoritesRoute) },
    )
}

@Composable
private fun FavoritesDestination(navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    FavoritesScreen(
        koinViewModel(),
        showsMediaBadges = settings.showsMediaBadges,
        onOpenItem = { navController.open(it) },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun TitleListDestination(route: TitleListRoute, navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    TitleListScreen(
        koinViewModel(key = route.listId) { parametersOf(route.listId) },
        title = route.title,
        showsMediaBadges = settings.showsMediaBadges,
        onOpenItem = { navController.open(it) },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun ProfileNavigation(profiles: ProfilesViewModel, navController: NavController) {
    val state by profiles.state.collectAsStateWithLifecycle()
    val activeId = state.active?.id
    var shownActiveId by rememberSaveable { mutableStateOf(activeId) }
    LaunchedEffect(profiles) {
        profiles.effects.collect { if (it is ProfilesEffect.AskPin) navController.navigate(PinRoute(it.id, opensEditor = false)) }
    }
    LaunchedEffect(state.showsPicker) {
        if (state.showsPicker) navController.navigate(ProfilePickerRoute) { launchSingleTop = true }
        else navController.popBackStack<ProfilePickerRoute>(inclusive = true)
    }
    LaunchedEffect(activeId) {
        if (activeId == null || activeId == shownActiveId) return@LaunchedEffect
        shownActiveId = activeId
        navController.navigate(HomeRoute) { popUpTo(navController.graph.id) { inclusive = true } }
    }
}

@Composable
private fun PinDestination(route: PinRoute, navController: NavController, profiles: ProfilesViewModel, layout: ShellLayout) {
    PinScreen(
        koinViewModel(key = route.profileId) { parametersOf(route.profileId) },
        onUnlocked = {
            navController.popBackStack()
            if (route.opensEditor) navController.navigate(EditProfileRoute(route.profileId))
            else profiles.onAction(ProfilesAction.Unlocked(route.profileId))
        },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun SettingsDestination(navController: NavController, appearance: AppearanceViewModel, pro: ProViewModel, profiles: ProfilesViewModel, layout: ShellLayout) {
    if (LocalWindowLayout.current.tier >= WindowTier.Medium) {
        SettingsSplit(navController, appearance, pro, profiles, layout)
    } else {
        SettingsMenu(appearance, pro, profiles, layout.contentPadding(), selected = null) { _, route -> navController.navigate(route) }
    }
}

@Composable
private fun SettingsSplit(navController: NavController, appearance: AppearanceViewModel, pro: ProViewModel, profiles: ProfilesViewModel, layout: ShellLayout) {
    val pane = rememberNavController()
    val paneEntry by pane.currentBackStackEntryAsState()
    var isSwitchingPage by remember { mutableStateOf(false) }
    val paneTransitions = remember { NavTransitions { isSwitchingPage } }
    LaunchedEffect(paneEntry) { isSwitchingPage = false }
    var selected by rememberSaveable { mutableStateOf(SettingsLink.Servers) }
    val padding = layout.contentPadding()
    val shape = RoundedCornerShape(SettingsPaneRadius)
    Row(
        Modifier
            .fillMaxSize()
            .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())
            .padding(start = TabletInset - SettingsMenuInset, end = TabletInset),
        horizontalArrangement = Arrangement.spacedBy(SettingsSplitGap - SettingsMenuInset),
    ) {
        Box(Modifier.width(LocalWindowLayout.current.settingsMenuWidth + SettingsMenuInset * 2)) {
            SettingsMenu(appearance, pro, profiles, PaddingValues(), selected) { link, route ->
                if (route == PaywallRoute) return@SettingsMenu navController.navigate(PaywallRoute)
                selected = link
                isSwitchingPage = true
                pane.navigate(route) { popUpTo(pane.graph.id) { inclusive = true } }
            }
        }
        Box(
            Modifier.weight(1f).fillMaxHeight().clip(shape).background(ArclightTheme.colors.surface).border(1.dp, ArclightTheme.colors.line, shape),
        ) {
            CompositionLocalProvider(
                LocalIsInSettingsPane provides true,
                LocalGoHome provides null,
                LocalShowsBackButton provides (paneEntry != null && pane.previousBackStackEntry != null),
            ) {
                NavHost(
                    pane,
                    startDestination = ServersRoute,
                    enterTransition = paneTransitions.enter,
                    exitTransition = paneTransitions.exit,
                    popEnterTransition = paneTransitions.popEnter,
                    popExitTransition = paneTransitions.popExit,
                    predictivePopEnterTransition = paneTransitions.swipeEnter,
                    predictivePopExitTransition = paneTransitions.swipeExit,
                ) {
                    settingsPages(pane, navController, appearance, pro, profiles, ShellLayout(isWide = true, hasTabBar = false, isPane = true))
                }
            }
        }
    }
}

private val SettingsPaneRadius = 32.dp
private val SettingsSplitGap = 28.dp
private val SettingsMenuInset = ArclightSpace.l

private val WindowLayout.settingsMenuWidth: Dp
    get() = if (tier == WindowTier.Large) 360.dp else 320.dp

@Composable
private fun SettingsMenu(
    appearance: AppearanceViewModel,
    pro: ProViewModel,
    profiles: ProfilesViewModel,
    contentPadding: PaddingValues,
    selected: SettingsLink?,
    onOpen: (SettingsLink, Any) -> Unit,
) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    val proState by pro.state.collectAsStateWithLifecycle()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    val home: HomeViewModel = koinViewModel()
    val homeState by home.state.collectAsStateWithLifecycle()
    val accountViewModel: AccountViewModel = koinViewModel()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    val traktViewModel: TraktViewModel = koinViewModel()
    val trakt by traktViewModel.state.collectAsStateWithLifecycle()
    SettingsScreen(
        serverCount = homeState.servers.size,
        themeName = settings.theme.name,
        pro = proState,
        account = account,
        trakt = trakt,
        profile = profilesState.active,
        profileCount = profilesState.tiles.size,
        onOpen = { link -> onOpen(link, link.route) },
        contentPadding = contentPadding,
        selected = selected,
    )
}

private val SettingsLink.route: Any get() = when (this) {
    SettingsLink.Servers -> ServersRoute
    SettingsLink.Playback -> PlaybackSettingsRoute
    SettingsLink.Subtitles -> SubtitleSettingsRoute
    SettingsLink.HomeScreen -> HomeLayoutRoute
    SettingsLink.Appearance -> AppearanceRoute
    SettingsLink.Motion -> MotionSettingsRoute
    SettingsLink.Profiles -> ManageProfilesRoute
    SettingsLink.Account -> AccountRoute
    SettingsLink.Trakt -> TraktRoute
    SettingsLink.About -> AboutRoute
}

@Composable
private fun ServersDestination(navController: NavController, shell: NavController, layout: ShellLayout) {
    val accountViewModel: AccountViewModel = koinViewModel()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    ServersScreen(
        koinViewModel(),
        koinViewModel(),
        syncsServers = account.syncsServers,
        onBack = { navController.popBackStack() },
        onAdd = { shell.navigate(AddServerRoute) },
        onOpenServer = { navController.navigate(ServerRoute(it)) },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun AccountDestination(navController: NavController, shell: NavController, pro: ProViewModel, layout: ShellLayout) {
    val proState by pro.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    AccountScreen(
        koinViewModel(),
        proState,
        onBack = { navController.popBackStack() },
        onCopy = { context.copyToClipboard(it) },
        showsCopyToast = !SYSTEM_CONFIRMS_COPY,
        onOpenPaywall = { shell.navigate(PaywallRoute) },
        onManageSubscription = { uriHandler.openUri(PLAY_SUBSCRIPTIONS_URL) },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun PaywallDestination(navController: NavController, pro: ProViewModel, layout: ShellLayout) {
    val proState by pro.state.collectAsStateWithLifecycle()
    val accountViewModel: AccountViewModel = koinViewModel()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    PaywallScreen(
        koinViewModel(),
        isPro = proState.status.isActive,
        onClose = { navController.popBackStack<PaywallRoute>(inclusive = true) },
        onEnterAccount = { navController.navigate(AccountRoute) }.takeIf { account.isAvailable && account.account == null },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun WelcomeDestination(navController: NavController, pro: ProViewModel, layout: ShellLayout) {
    val activity = LocalActivity.current
    val proState by pro.state.collectAsStateWithLifecycle()
    WelcomeScreen(
        koinViewModel(),
        koinViewModel(),
        isPro = proState.isPro,
        onAddServer = { navController.navigate(AddServerRoute) },
        onOpenPaywall = { navController.navigate(PaywallRoute) },
        onFinished = { navController.popBackStack<WelcomeRoute>(inclusive = true) },
        onExit = { activity?.finish() },
        contentPadding = layout.contentPadding(),
    )
}

private fun NavController.finishAddingServer() {
    if (!popBackStack<WelcomeRoute>(inclusive = true)) popBackStack()
}

@Composable
private fun BrowseDestination(route: BrowseRoute, navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    BrowseScreen(
        koinViewModel(key = route.parentIds.joinToString()) { parametersOf(route.target) },
        title = route.title,
        showsMediaBadges = settings.showsMediaBadges,
        onOpenItem = { navController.open(it) },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun DetailDestination(route: DetailRoute, navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    val playback: PlaybackSettingsViewModel = koinViewModel()
    val playsTrailersInApp by playback.playsTrailersInApp.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val capabilities = rememberDeviceCapabilities()
    val viewModel: DetailViewModel = koinViewModel(key = route.itemId) { parametersOf(SourceId(route.sourceId), ItemId(route.itemId), capabilities) }
    var hasResumed by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (hasResumed) viewModel.onAction(DetailAction.Refresh)
        hasResumed = true
        onPauseOrDispose {}
    }
    DetailScreen(
        viewModel,
        showsMediaBadges = settings.showsMediaBadges,
        onPlay = { item, start -> navController.play(item, start) },
        onOpenItem = { navController.open(it) },
        onOpenPerson = { navController.navigate(PersonRoute(route.sourceId, it.id.value)) },
        onOpenMediaInfo = { owner, versionId -> navController.navigate(MediaInfoRoute(owner.sourceId.value, owner.id.value, versionId?.value)) },
        onOpenRemoteTrailer = { url, videoId ->
            if (playsTrailersInApp && videoId != null) navController.navigate(TrailerRoute(videoId)) else uriHandler.openUri(url)
        },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun PlaylistDestination(route: PlaylistRoute, navController: NavController, layout: ShellLayout) {
    val viewModel: PlaylistViewModel = koinViewModel(key = route.itemId) { parametersOf(SourceId(route.sourceId), ItemId(route.itemId)) }
    var hasResumed by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (hasResumed) viewModel.onAction(PlaylistAction.Refresh)
        hasResumed = true
        onPauseOrDispose {}
    }
    PlaylistScreen(
        viewModel,
        title = route.title,
        onPlay = { item, start -> navController.play(item, start) },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun CollectionDestination(route: CollectionRoute, navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    val viewModel: CollectionViewModel = koinViewModel(key = route.itemId) { parametersOf(SourceId(route.sourceId), ItemId(route.itemId)) }
    var hasResumed by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (hasResumed) viewModel.onAction(CollectionAction.Refresh)
        hasResumed = true
        onPauseOrDispose {}
    }
    CollectionScreen(
        viewModel,
        showsMediaBadges = settings.showsMediaBadges,
        onOpenItem = { navController.open(it) },
        onPlay = { navController.play(it) },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun PersonDestination(route: PersonRoute, navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    val viewModel: PersonViewModel = koinViewModel(key = route.personId) { parametersOf(SourceId(route.sourceId), ItemId(route.personId)) }
    PersonScreen(
        viewModel,
        showsMediaBadges = settings.showsMediaBadges,
        onOpenItem = { navController.open(it) },
        onBack = { navController.popBackStack() },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun MediaInfoDestination(route: MediaInfoRoute, navController: NavController, layout: ShellLayout) {
    val capabilities = rememberDeviceCapabilities()
    val viewModel: MediaInfoViewModel = koinViewModel {
        parametersOf(SourceId(route.sourceId), ItemId(route.itemId), route.versionId?.let(::VersionId), capabilities)
    }
    MediaInfoScreen(viewModel, onBack = { navController.popBackStack() }, layout.contentPadding())
}

private fun NavBackStackEntry.opensTitle() = destination.hasRoute<DetailRoute>() || destination.hasRoute<PlaylistRoute>() || destination.hasRoute<CollectionRoute>()

private fun NavScope.isTabSwitch() = initialState.destination.tab() != null && targetState.destination.tab() != null

private fun NavScope.involvesPlayer() = initialState.destination.hasRoute<PlayerRoute>() || targetState.destination.hasRoute<PlayerRoute>()

private fun NavDestination.tab(): ShellTab? = when {
    hasRoute<HomeRoute>() -> ShellTab.Home
    hasRoute<LibraryRoute>() -> ShellTab.Library
    hasRoute<SearchRoute>() -> ShellTab.Search
    hasRoute<SettingsRoute>() -> ShellTab.Settings
    else -> null
}

private fun NavDestination.coversApp(): Boolean =
    hasRoute<PlayerRoute>() || hasRoute<TrailerRoute>() || hasRoute<ProfilePickerRoute>() || hasRoute<PinRoute>() || hasRoute<WelcomeRoute>() || hasRoute<AddServerRoute>() || hasRoute<PaywallRoute>()

private val ShellTab.route: Any
    get() = when (this) {
        ShellTab.Home -> HomeRoute
        ShellTab.Library -> LibraryRoute
        ShellTab.Search -> SearchRoute
        ShellTab.Settings -> SettingsRoute
    }

private fun NavController.selectTab(tab: ShellTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavController.goHome() {
    popBackStack<HomeRoute>(inclusive = false)
}

private fun NavController.canGoHome(): Boolean = !hasEntry<ProfilePickerRoute>() && !hasEntry<WelcomeRoute>()

private inline fun <reified T : Any> NavController.hasEntry(): Boolean = try {
    getBackStackEntry<T>()
    true
} catch (_: IllegalArgumentException) {
    false
}

internal fun NavController.open(item: MediaItem) {
    when (item.type) {
        MediaItemType.Movie, MediaItemType.Episode, MediaItemType.Series, MediaItemType.Video ->
            navigate(DetailRoute(item.sourceId.value, item.id.value))
        MediaItemType.Playlist -> navigate(PlaylistRoute(item.sourceId.value, item.id.value, item.title))
        MediaItemType.Collection -> navigate(CollectionRoute(item.sourceId.value, item.id.value))
        else -> navigate(BrowseRoute(BrowseTarget.folder(item), item.title))
    }
}

private fun NavController.seeAll(seeAll: HomeSeeAll) {
    when (seeAll) {
        is HomeSeeAll.Browse -> navigate(BrowseRoute(seeAll.target, seeAll.title))
        is HomeSeeAll.Listed -> navigate(TitleListRoute(seeAll.row.listId, seeAll.row.name))
        is HomeSeeAll.Folder -> with(seeAll.row) {
            navigate(if (isPlaylist) PlaylistRoute(sourceId, itemId, name) else CollectionRoute(sourceId, itemId))
        }
    }
}

internal fun NavController.play(item: MediaItem, start: PlaybackStart = PlaybackStart()) {
    navigate(PlayerRoute.of(item.sourceId.value, item.id.value, start))
}

private val SYSTEM_CONFIRMS_COPY = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

private fun Context.copyToClipboard(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
}
