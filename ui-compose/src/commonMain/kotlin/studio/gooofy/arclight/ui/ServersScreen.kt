package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.sources.presentation.AddressStep
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsAction
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsState
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsViewModel
import studio.gooofy.arclight.features.sources.presentation.UserStep
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.components.PasswordSignIn
import studio.gooofy.arclight.ui.components.ServerAddressFields
import studio.gooofy.arclight.ui.components.ServerUserList
import studio.gooofy.arclight.ui.components.StepColumn
import studio.gooofy.arclight.ui.components.StepError
import studio.gooofy.arclight.ui.components.StepHeader
import studio.gooofy.arclight.ui.theme.ArclightTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.library.presentation.ArtworkServerOption
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.library.domain.UnifiedLibrary
import studio.gooofy.arclight.features.library.presentation.UnifiedLibraryAction
import studio.gooofy.arclight.features.library.presentation.UnifiedLibraryViewModel
import studio.gooofy.arclight.features.library.presentation.artworkServerOptions
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.features.settings.presentation.ServersCopy
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.DangerRow
import studio.gooofy.arclight.ui.components.DenDialog
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.PickerOption
import studio.gooofy.arclight.ui.components.PickerSheet
import studio.gooofy.arclight.ui.components.ServerLogo
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.StatusDot
import studio.gooofy.arclight.ui.components.TitleAction
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun ServersScreen(
    viewModel: HomeViewModel,
    unifiedViewModel: UnifiedLibraryViewModel,
    syncsServers: Boolean,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenServer: (sourceId: String) -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val unified by unifiedViewModel.state.collectAsStateWithLifecycle()
    SettingsPage(ServersCopy.TITLE, onBack, contentPadding, action = TitleAction(ServersCopy.ADD, onAdd)) {
        if (state.servers.isNotEmpty()) {
            SettingsGroup(footer = ServersCopy.SYNCED_NOTE.takeIf { syncsServers }) {
                state.servers.forEachIndexed { index, server ->
                    if (index > 0) ListDivider()
                    ListRow(
                        server.name,
                        subtitle = server.summary,
                        leading = { ServerLogo(server.kind) },
                        trailing = { if (!server.isConnecting) StatusDot(isHealthy = server.error == null) },
                        onClick = { onOpenServer(server.sourceId.value) },
                    )
                }
            }
        }
        UnifiedLibraryGroup(unified, unified.artworkServerOptions(state.servers), unifiedViewModel::onAction)
    }
}

@Composable
private fun UnifiedLibraryGroup(settings: UnifiedLibrary, artworkServers: List<ArtworkServerOption>, onAction: (UnifiedLibraryAction) -> Unit) {
    var picksArtworkServer by remember { mutableStateOf(false) }
    SettingsGroup(header = ServersCopy.UNIFIED_LIBRARY) {
        ToggleRow(
            ServersCopy.MERGE_TITLES,
            settings.mergesTitles,
            { onAction(UnifiedLibraryAction.SetMergesTitles(it)) },
            subtitle = ServersCopy.MERGE_TITLES_NOTE,
            icon = ArclightIcons.Layout,
        )
        ListDivider()
        ToggleRow(
            ServersCopy.BEST_VERSION,
            settings.picksBestVersion,
            { onAction(UnifiedLibraryAction.SetPicksBestVersion(it)) },
            subtitle = ServersCopy.BEST_VERSION_NOTE,
            icon = ArclightIcons.Sparkle,
        )
        ListDivider()
        ToggleRow(
            ServersCopy.SEPARATE_LIBRARIES,
            settings.separatesLibraries,
            { onAction(UnifiedLibraryAction.SetSeparatesLibraries(it)) },
            subtitle = ServersCopy.SEPARATE_LIBRARIES_NOTE,
            icon = ArclightIcons.Lib,
        )
        artworkServers.firstOrNull { it.isSelected }?.let { selected ->
            ListDivider()
            ListRow(ServersCopy.ARTWORK, subtitle = ServersCopy.ARTWORK_NOTE, icon = ArclightIcons.Film, value = selected.name, onClick = { picksArtworkServer = true })
        }
    }
    if (picksArtworkServer) {
        PickerSheet(
            ServersCopy.ARTWORK,
            artworkServers.map { PickerOption(it.name, it.isSelected) },
            onDismiss = { picksArtworkServer = false },
        ) { index ->
            onAction(UnifiedLibraryAction.SetArtworkServer(artworkServers[index].sourceId))
            picksArtworkServer = false
        }
    }
}

@Composable
fun ServerScreen(homeViewModel: HomeViewModel, viewModel: ServerSettingsViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val home by homeViewModel.state.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val server = home.servers.firstOrNull { it.sourceId.value == state.sourceId } ?: return
    val userStep = state.userStep
    val addressStep = state.addressStep
    when {
        userStep != null -> StepColumn(contentPadding, onClose = { viewModel.onAction(ServerSettingsAction.CloseUsers) }) {
            UserStepContent(server.name, userStep, viewModel::onAction)
        }
        addressStep != null -> StepColumn(contentPadding, onClose = { viewModel.onAction(ServerSettingsAction.CloseAddress) }) {
            AddressStepContent(addressStep, viewModel::onAction)
        }
        else -> ServerSettings(server, state, viewModel::onAction, onRemove = {
            homeViewModel.onAction(HomeAction.RemoveServer(server.sourceId))
            onBack()
        }, onBack, contentPadding)
    }
}

@Composable
private fun ServerSettings(
    server: ServerSection,
    state: ServerSettingsState,
    onAction: (ServerSettingsAction) -> Unit,
    onRemove: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    var confirmsRemove by remember { mutableStateOf(false) }
    var addressToRemove by remember { mutableStateOf<String?>(null) }
    SettingsPage(server.name, onBack, contentPadding, isInline = true) {
        SettingsGroup {
            ListRow(ServersCopy.NAME, value = server.name, showsChevron = false)
            ListDivider()
            ListRow(ServersCopy.SIGNED_IN_AS, value = state.username, onClick = { onAction(ServerSettingsAction.OpenUsers) })
        }
        SettingsGroup(header = ServersCopy.ADDRESSES, footer = ServersCopy.ADDRESSES_NOTE) {
            state.addresses.forEach { address ->
                ListRow(
                    if (address.isHome) ServersCopy.AT_HOME else ServersCopy.AWAY,
                    subtitle = address.url,
                    showsChevron = false,
                    trailing = {
                        if (address.isCurrent && !server.isConnecting) StatusDot(isHealthy = server.error == null)
                        if (state.canRemoveAddresses) {
                            CircleButton(ArclightIcons.Trash, ServersCopy.REMOVE_ADDRESS, { addressToRemove = address.url }, size = 36.dp, container = ArclightTheme.colors.raised)
                        }
                    },
                )
                ListDivider()
            }
            ListRow(ServersCopy.ADD_ADDRESS, icon = ArclightIcons.Plus, showsChevron = false, onClick = { onAction(ServerSettingsAction.OpenAddAddress) })
        }
        if (server.libraries.isNotEmpty()) {
            SettingsGroup(header = ServersCopy.LIBRARIES) {
                server.libraries.forEachIndexed { index, library ->
                    if (index > 0) ListDivider()
                    ListRow(library.name, showsChevron = false)
                }
            }
        }
        SettingsGroup {
            DangerRow(ServersCopy.REMOVE) { confirmsRemove = true }
        }
    }
    if (confirmsRemove) {
        DenDialog(
            icon = ArclightIcons.Trash,
            title = ServersCopy.removeTitle(server.name),
            message = ServersCopy.REMOVE_MESSAGE,
            confirm = ServersCopy.REMOVE_CONFIRM,
            onConfirm = {
                confirmsRemove = false
                onRemove()
            },
            onDismiss = { confirmsRemove = false },
        )
    }
    addressToRemove?.let { url ->
        DenDialog(
            icon = ArclightIcons.Trash,
            title = ServersCopy.REMOVE_ADDRESS_TITLE,
            message = ServersCopy.removeAddressMessage(url),
            confirm = ServersCopy.REMOVE_CONFIRM,
            onConfirm = {
                addressToRemove = null
                onAction(ServerSettingsAction.RemoveAddress(url))
            },
            onDismiss = { addressToRemove = null },
        )
    }
}

@Composable
private fun ColumnScope.UserStepContent(serverName: String, step: UserStep, onAction: (ServerSettingsAction) -> Unit) {
    StepHeader(serverName, ServersCopy.USERS_MESSAGE)
    if (step.isLoading) {
        LoadingDial()
    } else {
        ServerUserList(step.users, step.marked, { onAction(ServerSettingsAction.ChooseUser(it)) })
    }
    step.chosen?.takeIf { it.hasPassword }?.let { chosen ->
        PasswordSignIn(chosen, step.password, step.isSigningIn, { onAction(ServerSettingsAction.PasswordChanged(it)) }) { onAction(ServerSettingsAction.SignIn) }
    }
    StepError(step.error)
}

@Composable
private fun AddressStepContent(step: AddressStep, onAction: (ServerSettingsAction) -> Unit) {
    StepHeader(ServersCopy.ADD_ADDRESS, ServersCopy.ADD_ADDRESS_MESSAGE)
    ServerAddressFields(
        step.address,
        onSchemeChange = { onAction(ServerSettingsAction.AddressSchemeChanged(it)) },
        onHostChange = { onAction(ServerSettingsAction.AddressHostChanged(it)) },
        onPathChange = { onAction(ServerSettingsAction.AddressPathChanged(it)) },
    )
    StepError(step.error)
    ArclightButton(
        ServersCopy.ADD_ADDRESS_CONFIRM,
        { onAction(ServerSettingsAction.SaveAddress) },
        Modifier.fillMaxWidth(),
        enabled = step.canSave,
        isLoading = step.isSaving,
    )
}

private val ServerSection.summary: String
    get() = error?.userMessage ?: if (isConnecting) ServersCopy.connecting(kind) else ServersCopy.summary(kind, libraries.size)
