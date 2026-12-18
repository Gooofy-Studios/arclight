package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.ServerAddressFields
import studio.gooofy.arclight.core.model.ServerUser
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerEffect
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.AppTile
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.Avatar
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

internal val FormMaxWidth = 520.dp

@Composable
fun AddServerScreen(viewModel: AddServerViewModel, onServerAdded: () -> Unit, onBack: (() -> Unit)?, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { if (it == AddServerEffect.ServerAdded) onServerAdded() }
    }
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = FormMaxWidth).fillMaxWidth().padding(horizontal = ArclightSpace.xl + 2.dp, vertical = ArclightSpace.xl),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            onBack?.let { CircleButton(ArclightIcons.ArrowBack, "Back", it) }
            AppTile(92.dp)
            Text("Connect your media server", style = ArclightTheme.typography.largeTitle, modifier = Modifier.padding(top = ArclightSpace.s))
            Text(
                "Arclight plays from the Emby server you already have. Enter its address and your account.",
                style = ArclightTheme.typography.body,
                color = ArclightTheme.colors.muted,
                modifier = Modifier.padding(bottom = ArclightSpace.s),
            )
            DiscoveredServers(state.isSearching, state.discovered) { viewModel.onAction(AddServerAction.ChooseDiscovered(it)) }
            ServerAddressFields(
                state.address,
                onSchemeChange = { viewModel.onAction(AddServerAction.SchemeChanged(it)) },
                onHostChange = { viewModel.onAction(AddServerAction.HostChanged(it)) },
                onPathChange = { viewModel.onAction(AddServerAction.PathChanged(it)) },
            )
            if (state.users.isNotEmpty()) ServerUsers(state.users) { viewModel.onAction(AddServerAction.PickUser(it)) }
            ArclightTextField(
                value = state.username,
                onValueChange = { viewModel.onAction(AddServerAction.UsernameChanged(it)) },
                label = "Username",
                placeholder = "Leave empty to pick from a list",
            )
            ArclightTextField(
                value = state.password,
                onValueChange = { viewModel.onAction(AddServerAction.PasswordChanged(it)) },
                label = "Password",
                placeholder = "Optional",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                isSecret = true,
            )
            state.error?.let { Text(it.userMessage, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.accent) }
            ArclightButton(
                "Connect",
                onClick = { viewModel.onAction(AddServerAction.Submit) },
                modifier = Modifier.fillMaxWidth().padding(top = ArclightSpace.xs),
                enabled = state.canSubmit,
                isLoading = state.isSubmitting,
            )
        }
    }
}

@Composable
private fun ServerUsers(users: List<ServerUser>, onPick: (ServerUser) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        FieldLabel("Who's signing in?")
        ListCard {
            users.forEachIndexed { index, user ->
                if (index > 0) ListDivider()
                ListRow(
                    title = user.name,
                    subtitle = "Needs a password".takeIf { user.hasPassword },
                    onClick = { onPick(user) },
                    leading = { Avatar(user.name, size = 36.dp) },
                )
            }
        }
    }
}

@Composable
private fun DiscoveredServers(isSearching: Boolean, servers: List<DiscoveredServer>, onChoose: (DiscoveredServer) -> Unit) {
    if (!isSearching && servers.isEmpty()) return
    Column(Modifier.padding(bottom = ArclightSpace.s), verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Text("On your network", style = ArclightTheme.typography.section)
        ListCard {
            if (isSearching) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = ArclightSpace.l, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = ArclightTheme.colors.accent, strokeWidth = 2.dp)
                    Text("Looking for servers", style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
                }
            } else {
                servers.forEachIndexed { index, server ->
                    if (index > 0) ListDivider()
                    ListRow(
                        title = server.name,
                        subtitle = server.address,
                        onClick = { onChoose(server) },
                        leading = { Avatar(server.name, size = 36.dp) },
                    )
                }
            }
        }
    }
}
