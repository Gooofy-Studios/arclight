package studio.gooofy.arclight.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import org.koin.compose.koinInject
import studio.gooofy.arclight.features.cast.data.CastReceiverHost
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import studio.gooofy.arclight.features.library.presentation.HomeSeeAll
import studio.gooofy.arclight.core.model.ItemFilters
import kotlinx.serialization.json.Json
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import studio.gooofy.arclight.android.player.PlayerScreen
import studio.gooofy.arclight.android.player.rememberDeviceCapabilities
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
import studio.gooofy.arclight.features.library.domain.BrowseSource
import studio.gooofy.arclight.features.library.domain.BrowseTarget
import studio.gooofy.arclight.features.library.presentation.DetailAction
import studio.gooofy.arclight.features.library.presentation.DetailViewModel
import studio.gooofy.arclight.features.library.presentation.PersonViewModel
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeGreeting
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.CollectionAction
import studio.gooofy.arclight.features.library.presentation.CollectionViewModel
import studio.gooofy.arclight.features.library.presentation.PlaylistAction
import studio.gooofy.arclight.features.library.presentation.PlaylistViewModel
import studio.gooofy.arclight.features.playback.presentation.MediaInfoViewModel
import studio.gooofy.arclight.features.playback.presentation.PlaybackSettingsViewModel
import studio.gooofy.arclight.features.pro.presentation.ProAction
import studio.gooofy.arclight.features.pro.presentation.ProViewModel
import studio.gooofy.arclight.features.profiles.presentation.ProfilesAction
import studio.gooofy.arclight.features.profiles.presentation.ProfilesEffect
import studio.gooofy.arclight.features.profiles.presentation.ProfilesState
import studio.gooofy.arclight.features.profiles.presentation.ProfilesViewModel
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.AboutScreen
import studio.gooofy.arclight.ui.AccountScreen
import studio.gooofy.arclight.ui.AddServerScreen
import studio.gooofy.arclight.ui.AddHomeRowScreen
import studio.gooofy.arclight.ui.AppearanceScreen
import studio.gooofy.arclight.ui.HomeLayoutScreen
import studio.gooofy.arclight.ui.AudioLanguageScreen
import studio.gooofy.arclight.ui.BrowseScreen
import studio.gooofy.arclight.ui.CollectionScreen
import studio.gooofy.arclight.ui.FavoritesScreen
import studio.gooofy.arclight.ui.ItemMenuHost
import studio.gooofy.arclight.ui.LibraryScreen
import studio.gooofy.arclight.ui.DetailScreen
import studio.gooofy.arclight.ui.PersonScreen
import studio.gooofy.arclight.ui.EditProfileScreen
import studio.gooofy.arclight.ui.ManageProfilesScreen
import studio.gooofy.arclight.ui.PinScreen
import studio.gooofy.arclight.ui.ProfilePickerScreen
import studio.gooofy.arclight.ui.HomeScreen
import studio.gooofy.arclight.ui.MediaInfoScreen
import studio.gooofy.arclight.ui.PaywallScreen
import studio.gooofy.arclight.ui.PlaybackSettingsScreen
import studio.gooofy.arclight.ui.PlaylistScreen
import studio.gooofy.arclight.ui.SearchCallbacks
import studio.gooofy.arclight.ui.SearchScreen
import studio.gooofy.arclight.ui.SettingsLink
import studio.gooofy.arclight.ui.SettingsScreen
import studio.gooofy.arclight.ui.ServerScreen
import studio.gooofy.arclight.ui.ServersScreen
import studio.gooofy.arclight.ui.SubtitleSettingsScreen
import studio.gooofy.arclight.ui.TraktScreen
import studio.gooofy.arclight.ui.components.DenBackground
import studio.gooofy.arclight.ui.theme.ArclightDarkTheme
import java.time.LocalTime

@Serializable private data object HomeRoute
@Serializable private data object LibraryRoute
@Serializable private data object SearchRoute
@Serializable private data object SettingsRoute
@Serializable private data object AppearanceRoute
@Serializable private data object HomeLayoutRoute
@Serializable private data object AddHomeRowRoute
@Serializable private data object AudioLanguageRoute
@Serializable private data object ServersRoute
@Serializable private data class ServerRoute(val sourceId: String)
@Serializable private data object PlaybackSettingsRoute
@Serializable private data object SubtitleSettingsRoute
@Serializable private data object TraktRoute
@Serializable private data object AboutRoute
@Serializable private data class AddServerRoute(val isOnboarding: Boolean)
@Serializable private data object PaywallRoute
@Serializable private data object AccountRoute
@Serializable private data object ProfilePickerRoute
@Serializable private data object ManageProfilesRoute
@Serializable private data class EditProfileRoute(val profileId: String?)
@Serializable private data class PinRoute(val profileId: String, val opensEditor: Boolean)
@Serializable
private data class BrowseRoute(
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
@Serializable private data class DetailRoute(val sourceId: String, val itemId: String)
@Serializable private data class CollectionRoute(val sourceId: String, val itemId: String)
@Serializable private data class PersonRoute(val sourceId: String, val personId: String)
@Serializable private data class TrailerRoute(val videoId: String)
@Serializable private data object FavoritesRoute
@Serializable private data class PlaylistRoute(val sourceId: String, val itemId: String, val title: String)
@Serializable private data class MediaInfoRoute(val sourceId: String, val itemId: String, val versionId: String?)

@Serializable
private data class PlayerRoute(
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

private val WideLayoutMinWidth = 600.dp
private const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions?package=com.gooofystudios.arclight"

@Composable
fun ArclightNavHost(appearance: AppearanceViewModel) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val currentTab = entry?.destination?.tab()
    val pro: ProViewModel = koinViewModel()
    val profiles: ProfilesViewModel = koinViewModel()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    IntroOffer(pro, isPlaying = entry?.destination?.hasRoute<PlayerRoute>() == true) { navController.navigate(PaywallRoute) }
    ProfileNavigation(profiles, navController)
    CastRequests(navController)
    BoxWithConstraints {
        val layout = ShellLayout(isWide = maxWidth >= WideLayoutMinWidth, hasTabBar = currentTab != null)
        DenBackground {
            ItemMenuHost(
                koinViewModel(),
                onPlay = { navController.play(it) },
                onOpen = { navController.open(it) },
                contentPadding = PaddingValues(bottom = layout.contentPadding().calculateBottomPadding()),
            ) {
                NavHost(navController, startDestination = HomeRoute) {
                    composable<HomeRoute> { HomeDestination(navController, appearance, pro, profiles, layout) }
                    composable<LibraryRoute> { LibraryDestination(navController, appearance, layout) }
                    composable<SearchRoute> {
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
                    composable<SettingsRoute> { SettingsDestination(navController, appearance, pro, profilesState, layout) }
                    composable<ProfilePickerRoute> {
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
                    composable<ManageProfilesRoute> {
                        ManageProfilesScreen(
                            profilesState,
                            onOpen = { tile ->
                                val isLocked = tile.hasPin && tile.id != profilesState.active?.id
                                navController.navigate(if (isLocked) PinRoute(tile.id, opensEditor = true) else EditProfileRoute(tile.id))
                            },
                            onAdd = { navController.navigate(EditProfileRoute(null)) },
                            onBack = { navController.popBackStack() },
                            contentPadding = layout.contentPadding(),
                        )
                    }
                    composable<EditProfileRoute> { entry ->
                        val route = entry.toRoute<EditProfileRoute>()
                        EditProfileScreen(
                            koinViewModel(key = route.profileId ?: "new") { parametersOf(route.profileId) },
                            onFinished = { navController.popBackStack() },
                            contentPadding = layout.contentPadding(),
                        )
                    }
                    composable<PinRoute> { entry -> PinDestination(entry.toRoute(), navController, profiles, layout) }
                    composable<AccountRoute> { AccountDestination(navController, pro, layout) }
                    composable<PaywallRoute> { PaywallDestination(navController, pro, layout) }
                    composable<AppearanceRoute> { AppearanceScreen(appearance, onBack = { navController.popBackStack() }, layout.contentPadding()) }
                    composable<HomeLayoutRoute> {
                        HomeLayoutScreen(koinViewModel(), onBack = { navController.popBackStack() }, onAddRow = { navController.navigate(AddHomeRowRoute) }, layout.contentPadding())
                    }
                    composable<AddHomeRowRoute> { AddHomeRowScreen(koinViewModel(), onFinished = { navController.popBackStack() }, layout.contentPadding()) }
                    composable<AudioLanguageRoute> { AudioLanguageScreen(koinViewModel(), onBack = { navController.popBackStack() }, layout.contentPadding()) }
                    composable<ServersRoute> { ServersDestination(navController, pro, layout) }
                    composable<ServerRoute> { entry ->
                        ServerScreen(koinViewModel(), koinViewModel { parametersOf(entry.toRoute<ServerRoute>().sourceId) }, onBack = { navController.popBackStack() }, layout.contentPadding())
                    }
                    composable<PlaybackSettingsRoute> {
                        PlaybackSettingsScreen(
                            koinViewModel(),
                            convertsProfileSeven = rememberDeviceCapabilities().convertsProfileSeven,
                            onBack = { navController.popBackStack() },
                            onOpenAudioLanguage = { navController.navigate(AudioLanguageRoute) },
                            onOpenPaywall = { navController.navigate(PaywallRoute) },
                            contentPadding = layout.contentPadding(),
                        )
                    }
                    composable<SubtitleSettingsRoute> { SubtitleSettingsScreen(koinViewModel(), onBack = { navController.popBackStack() }, layout.contentPadding()) }
                    composable<TraktRoute> { TraktScreen(onBack = { navController.popBackStack() }, layout.contentPadding()) }
                    composable<AboutRoute> { AboutScreen("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", onBack = { navController.popBackStack() }, layout.contentPadding()) }
                    composable<AddServerRoute> { entry ->
                        val route = entry.toRoute<AddServerRoute>()
                        AddServerScreen(
                            koinViewModel(),
                            onServerAdded = { navController.popBackStack() },
                            onBack = if (route.isOnboarding) null else ({ navController.popBackStack() }),
                            contentPadding = layout.contentPadding(),
                        )
                    }
                    composable<BrowseRoute> { entry -> BrowseDestination(entry.toRoute(), navController, appearance, layout) }
                    composable<DetailRoute> { entry -> DetailDestination(entry.toRoute(), navController, appearance, layout) }
                    composable<PlaylistRoute> { entry -> PlaylistDestination(entry.toRoute(), navController, layout) }
                    composable<CollectionRoute> { entry -> CollectionDestination(entry.toRoute(), navController, appearance, layout) }
                    composable<PersonRoute> { entry -> PersonDestination(entry.toRoute(), navController, appearance, layout) }
                    composable<TrailerRoute> { entry -> TrailerScreen(entry.toRoute<TrailerRoute>().videoId, onClose = { navController.popBackStack() }) }
                    composable<FavoritesRoute> { FavoritesDestination(navController, appearance, layout) }
                    composable<MediaInfoRoute> { entry -> MediaInfoDestination(entry.toRoute(), navController, layout) }
                    composable<PlayerRoute> { entry ->
                        val route = entry.toRoute<PlayerRoute>()
                        ArclightDarkTheme {
                            PlayerScreen(SourceId(route.sourceId), ItemId(route.itemId), route.start, onBack = { navController.popBackStack() })
                        }
                    }
                }
                currentTab?.let { tab -> ShellTabBar(tab, layout.isWide, showsSettings = !profilesState.isKid) { navController.selectTab(it) } }
            }
            CastSignInOverlay()
        }
    }
}

@Composable
private fun CastRequests(navController: NavController) {
    val receiver: CastReceiverHost = koinInject()
    LaunchedEffect(receiver) {
        receiver.requests.collect { request ->
            navController.navigate(PlayerRoute.of(request.sourceId, request.itemId, request.start)) {
                popUpTo<PlayerRoute> { inclusive = true }
            }
        }
    }
}

data class ShellLayout(val isWide: Boolean, val hasTabBar: Boolean) {
    @Composable
    fun contentPadding(): PaddingValues {
        val safe = WindowInsets.safeDrawing.asPaddingValues()
        val tabBarSpace = if (hasTabBar) TabBarClearance else 0.dp
        return PaddingValues(
            top = safe.calculateTopPadding() + if (isWide) tabBarSpace else ContentInset,
            bottom = safe.calculateBottomPadding() + if (isWide) ContentInset else tabBarSpace + ContentInset,
        )
    }

    private companion object {
        val TabBarClearance = 84.dp
        val ContentInset = 16.dp
    }
}

@Composable
private fun HomeDestination(navController: NavController, appearance: AppearanceViewModel, pro: ProViewModel, profiles: ProfilesViewModel, layout: ShellLayout) {
    val viewModel: HomeViewModel = koinViewModel()
    val proState by pro.state.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by appearance.state.collectAsStateWithLifecycle()
    val profilesState by profiles.state.collectAsStateWithLifecycle()
    var hasResumed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.hasServers) {
        if (!state.hasServers && profilesState.isMainActive) navController.navigate(AddServerRoute(isOnboarding = true))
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
        onOpenItem = { navController.open(it) },
        onPlayItem = { navController.play(it) },
        contentPadding = layout.contentPadding(),
        showsWordmark = !layout.isWide,
        profile = profilesState.active.takeIf { profilesState.hasProfiles },
        onProfiles = { profiles.onAction(ProfilesAction.ShowPicker) },
        onEditHome = { navController.navigate(if (proState.isPro) HomeLayoutRoute else PaywallRoute) },
        onSeeAll = { navController.seeAll(it) },
    )
}

@Composable
private fun LibraryDestination(navController: NavController, appearance: AppearanceViewModel, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    LibraryScreen(
        koinViewModel(),
        browseViewModel = { segment -> koinViewModel(key = segment.title) { parametersOf(segment.target) } },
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
private fun IntroOffer(pro: ProViewModel, isPlaying: Boolean, onShow: () -> Unit) {
    val state by pro.state.collectAsStateWithLifecycle()
    val isDue = state.hasIntroOffer && !isPlaying
    LaunchedEffect(isDue) {
        if (!isDue) return@LaunchedEffect
        pro.onAction(ProAction.IntroOfferShown)
        onShow()
    }
}

@Composable
private fun SettingsDestination(navController: NavController, appearance: AppearanceViewModel, pro: ProViewModel, profiles: ProfilesState, layout: ShellLayout) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    val proState by pro.state.collectAsStateWithLifecycle()
    val home: HomeViewModel = koinViewModel()
    val homeState by home.state.collectAsStateWithLifecycle()
    val accountViewModel: AccountViewModel = koinViewModel()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    val gated = { route: Any -> navController.navigate(if (proState.isPro) route else PaywallRoute) }
    SettingsScreen(
        serverCount = homeState.servers.size,
        themeName = settings.theme.name,
        pro = proState,
        account = account,
        profile = profiles.active,
        profileCount = profiles.tiles.size,
        onOpen = { link ->
            when (link) {
                SettingsLink.Servers -> navController.navigate(ServersRoute)
                SettingsLink.Playback -> navController.navigate(PlaybackSettingsRoute)
                SettingsLink.Subtitles -> navController.navigate(SubtitleSettingsRoute)
                SettingsLink.HomeScreen -> gated(HomeLayoutRoute)
                SettingsLink.Appearance -> navController.navigate(AppearanceRoute)
                SettingsLink.Profiles -> gated(ManageProfilesRoute)
                SettingsLink.Account -> navController.navigate(AccountRoute)
                SettingsLink.Trakt -> navController.navigate(TraktRoute)
                SettingsLink.About -> navController.navigate(AboutRoute)
            }
        },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun ServersDestination(navController: NavController, pro: ProViewModel, layout: ShellLayout) {
    val proState by pro.state.collectAsStateWithLifecycle()
    val accountViewModel: AccountViewModel = koinViewModel()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    ServersScreen(
        koinViewModel(),
        koinViewModel(),
        syncsServers = account.syncsServers,
        onBack = { navController.popBackStack() },
        onAdd = { count -> navController.navigate(if (proState.canAddServer(count)) AddServerRoute(isOnboarding = false) else PaywallRoute) },
        onOpenServer = { navController.navigate(ServerRoute(it)) },
        contentPadding = layout.contentPadding(),
    )
}

@Composable
private fun AccountDestination(navController: NavController, pro: ProViewModel, layout: ShellLayout) {
    val proState by pro.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    AccountScreen(
        koinViewModel(),
        proState,
        onBack = { navController.popBackStack() },
        onCopy = { context.copyToClipboard(it) },
        onOpenPaywall = { navController.navigate(PaywallRoute) },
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

private fun NavDestination.tab(): ShellTab? = when {
    hasRoute<HomeRoute>() -> ShellTab.Home
    hasRoute<LibraryRoute>() -> ShellTab.Library
    hasRoute<SearchRoute>() -> ShellTab.Search
    hasRoute<SettingsRoute>() -> ShellTab.Settings
    else -> null
}

private fun NavController.selectTab(tab: ShellTab) {
    val route: Any = when (tab) {
        ShellTab.Home -> HomeRoute
        ShellTab.Library -> LibraryRoute
        ShellTab.Search -> SearchRoute
        ShellTab.Settings -> SettingsRoute
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavController.open(item: MediaItem) {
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
        is HomeSeeAll.Folder -> with(seeAll.row) {
            navigate(if (isPlaylist) PlaylistRoute(sourceId, itemId, name) else CollectionRoute(sourceId, itemId))
        }
    }
}

private fun NavController.play(item: MediaItem, start: PlaybackStart = PlaybackStart()) {
    navigate(PlayerRoute.of(item.sourceId.value, item.id.value, start))
}

private fun Context.copyToClipboard(text: String) {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
}
