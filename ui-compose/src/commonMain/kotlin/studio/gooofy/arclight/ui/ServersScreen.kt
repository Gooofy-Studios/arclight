package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.features.settings.presentation.ServersCopy
import studio.gooofy.arclight.ui.components.DangerRow
import studio.gooofy.arclight.ui.components.DenDialog
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.ServerLogo
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.StatusDot
import studio.gooofy.arclight.ui.components.TitleAction
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun ServersScreen(
    viewModel: HomeViewModel,
    syncsServers: Boolean,
    onBack: () -> Unit,
    onAdd: (serverCount: Int) -> Unit,
    onOpenServer: (sourceId: String) -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsPage(ServersCopy.TITLE, onBack, contentPadding, action = TitleAction(ServersCopy.ADD) { onAdd(state.servers.size) }) {
        if (state.servers.isNotEmpty()) {
            SettingsGroup(footer = ServersCopy.SYNCED_NOTE.takeIf { syncsServers }) {
                state.servers.forEachIndexed { index, server ->
                    if (index > 0) ListDivider()
                    ListRow(
                        server.name,
                        subtitle = server.summary,
                        leading = { ServerLogo() },
                        trailing = { StatusDot(isHealthy = server.error == null) },
                        onClick = { onOpenServer(server.sourceId.value) },
                    )
                }
            }
        }
    }
}

@Composable
fun ServerScreen(viewModel: HomeViewModel, sourceId: String, onBack: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val server = state.servers.firstOrNull { it.sourceId.value == sourceId } ?: return
    var confirmsRemove by remember { mutableStateOf(false) }
    SettingsPage(server.name, onBack, contentPadding, isInline = true) {
        SettingsGroup {
            ListRow(ServersCopy.NAME, value = server.name, showsChevron = false)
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
                viewModel.onAction(HomeAction.RemoveServer(server.sourceId))
                onBack()
            },
            onDismiss = { confirmsRemove = false },
        )
    }
}

private val ServerSection.summary: String
    get() = error?.userMessage ?: ServersCopy.summary(libraries.size)
