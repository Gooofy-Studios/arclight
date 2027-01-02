package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.TvServerUserPanel
import studio.gooofy.arclight.android.tv.TvTextPanel
import studio.gooofy.arclight.android.tv.TvUserStep
import studio.gooofy.arclight.features.library.domain.UnifiedLibrary
import studio.gooofy.arclight.features.library.presentation.ArtworkServerOption
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.library.presentation.UnifiedLibraryAction
import studio.gooofy.arclight.features.library.presentation.UnifiedLibraryViewModel
import studio.gooofy.arclight.features.library.presentation.artworkServerOptions
import studio.gooofy.arclight.features.settings.presentation.ServersCopy
import studio.gooofy.arclight.features.sources.presentation.AddServerCopy
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsAction
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsState
import studio.gooofy.arclight.features.sources.presentation.ServerSettingsViewModel
import studio.gooofy.arclight.features.sources.presentation.summary
import studio.gooofy.arclight.ui.components.ServerLogo
import studio.gooofy.arclight.ui.components.StatusDot
import studio.gooofy.arclight.ui.summary
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun TvServersSettings(viewModel: HomeViewModel, unifiedViewModel: UnifiedLibraryViewModel, syncsServers: Boolean, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val unified by unifiedViewModel.state.collectAsStateWithLifecycle()
    SettingsPage(ServersCopy.TITLE) {
        SettingsGroup(footer = ServersCopy.SYNCED_NOTE.takeIf { syncsServers }) {
            state.servers.forEach { server ->
                SettingRow(
                    server.name,
                    { onOpen(server.sourceId.value) },
                    subtitle = server.summary,
                    opens = true,
                    focusKey = server.sourceId.value,
                    trailing = { if (!server.isConnecting) StatusDot(isHealthy = server.error == null) },
                    leading = { ServerLogo(server.kind, 28.dp) },
                )
            }
            SettingRow(AddServerCopy.TITLE, onAdd, icon = ArclightIcons.Plus, opens = true)
        }
        UnifiedLibraryGroup(unified, unified.artworkServerOptions(state.servers), unifiedViewModel::onAction)
    }
}

@Composable
private fun UnifiedLibraryGroup(settings: UnifiedLibrary, artworkServers: List<ArtworkServerOption>, onAction: (UnifiedLibraryAction) -> Unit) {
    SettingsGroup(ServersCopy.UNIFIED_LIBRARY) {
        SwitchRow(ServersCopy.MERGE_TITLES, settings.mergesTitles, { onAction(UnifiedLibraryAction.SetMergesTitles(it)) }, ServersCopy.MERGE_TITLES_NOTE, ArclightIcons.Layout)
        SwitchRow(ServersCopy.BEST_VERSION, settings.picksBestVersion, { onAction(UnifiedLibraryAction.SetPicksBestVersion(it)) }, ServersCopy.BEST_VERSION_NOTE, ArclightIcons.Sparkle)
        SwitchRow(ServersCopy.SEPARATE_LIBRARIES, settings.separatesLibraries, { onAction(UnifiedLibraryAction.SetSeparatesLibraries(it)) }, ServersCopy.SEPARATE_LIBRARIES_NOTE, ArclightIcons.Lib)
        artworkServers.firstOrNull { it.isSelected }?.let { selected ->
            ChoiceRow(ServersCopy.ARTWORK, artworkServers, selected, { it.name }, ServersCopy.ARTWORK_NOTE, ArclightIcons.Film) { onAction(UnifiedLibraryAction.SetArtworkServer(it.sourceId)) }
        }
    }
}

@Composable
fun TvServerSettings(homeViewModel: HomeViewModel, viewModel: ServerSettingsViewModel, onRemoved: () -> Unit) {
    val home by homeViewModel.state.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val server = home.servers.firstOrNull { it.sourceId.value == state.sourceId } ?: return
    SettingsPage(server.name) {
        SettingsGroup {
            SettingRow(ServersCopy.SIGNED_IN_AS, { viewModel.onAction(ServerSettingsAction.OpenUsers) }, value = state.username, opens = true)
        }
        Addresses(server, state, viewModel::onAction)
        if (server.libraries.isNotEmpty()) SettingsNote("${ServersCopy.LIBRARIES}: ${server.libraries.joinToString(", ") { it.name }}", Modifier.padding(horizontal = 15.dp))
        SettingsGroup {
            DangerRow(ServersCopy.REMOVE, ServersCopy.removeTitle(server.name), ServersCopy.REMOVE_MESSAGE, ServersCopy.REMOVE_CONFIRM) {
                homeViewModel.onAction(HomeAction.RemoveServer(server.sourceId))
                onRemoved()
            }
        }
    }
    state.userStep?.let { step ->
        TvServerUserPanel(
            server.name,
            ServersCopy.USERS_MESSAGE,
            TvUserStep(step.users, step.marked, step.chosen, step.isLoading, step.isSigningIn, step.error),
            onChoose = { viewModel.onAction(ServerSettingsAction.ChooseUser(it)) },
            onPassword = {
                viewModel.onAction(ServerSettingsAction.PasswordChanged(it))
                viewModel.onAction(ServerSettingsAction.SignIn)
            },
            onClose = { viewModel.onAction(ServerSettingsAction.CloseUsers) },
        )
    }
    state.addressStep?.let { step ->
        TvTextPanel(
            ServersCopy.ADD_ADDRESS,
            "media.example.com",
            ServersCopy.ADD_ADDRESS_CONFIRM,
            { viewModel.onAction(ServerSettingsAction.CloseAddress) },
            step.error?.userMessage ?: ServersCopy.ADD_ADDRESS_MESSAGE,
            isLoading = step.isSaving,
        ) {
            viewModel.onAction(ServerSettingsAction.AddressHostChanged(it))
            viewModel.onAction(ServerSettingsAction.SaveAddress)
        }
    }
}

@Composable
private fun Addresses(server: ServerSection, state: ServerSettingsState, onAction: (ServerSettingsAction) -> Unit) {
    var toRemove by remember { mutableStateOf<String?>(null) }
    SettingsGroup(ServersCopy.ADDRESSES, ServersCopy.ADDRESSES_NOTE) {
        state.addresses.forEach { address ->
            SettingRow(
                if (address.isHome) ServersCopy.AT_HOME else ServersCopy.AWAY,
                { if (state.canRemoveAddresses) toRemove = address.url },
                subtitle = address.url,
                opens = state.canRemoveAddresses,
                focusKey = address.url,
                trailing = { if (address.isCurrent && !server.isConnecting) StatusDot(isHealthy = server.error == null) },
            )
        }
        SettingRow(ServersCopy.ADD_ADDRESS, { onAction(ServerSettingsAction.OpenAddAddress) }, icon = ArclightIcons.Plus)
    }
    toRemove?.let { url ->
        ConfirmPanel(ServersCopy.REMOVE_ADDRESS_TITLE, ServersCopy.removeAddressMessage(url), listOf(ServersCopy.REMOVE_CONFIRM), { toRemove = null }) {
            toRemove = null
            onAction(ServerSettingsAction.RemoveAddress(url))
        }
    }
}
