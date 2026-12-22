package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.sources.presentation.AddServerCopy
import studio.gooofy.arclight.features.sources.presentation.AddServerState
import studio.gooofy.arclight.features.sources.presentation.summary
import studio.gooofy.arclight.ui.components.ServerLogo
import studio.gooofy.arclight.ui.theme.ArclightRadius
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerEffect
import studio.gooofy.arclight.features.sources.presentation.AddServerViewModel
import studio.gooofy.arclight.ui.components.ArclightButton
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

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AddServerScreen(viewModel: AddServerViewModel, onServerAdded: () -> Unit, onBack: (() -> Unit)?, onCopy: (String) -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { if (it == AddServerEffect.ServerAdded) onServerAdded() }
    }
    val kind = state.kind
    if (kind == null) {
        SourcePicker(state, viewModel::onAction, onBack, contentPadding)
    } else {
        BackHandler { viewModel.onAction(AddServerAction.BackToSources) }
        val link = state.link
        if (link == null) ConnectForm(state, kind, viewModel::onAction, contentPadding) else LinkAccountScreen(link, kind, viewModel::onAction, onCopy, contentPadding)
    }
}

@Composable
internal fun FormColumn(contentPadding: PaddingValues, spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = FormMaxWidth).fillMaxWidth().padding(horizontal = ArclightSpace.xl + 2.dp, vertical = ArclightSpace.xl),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
private fun SourcePicker(state: AddServerState, onAction: (AddServerAction) -> Unit, onBack: (() -> Unit)?, contentPadding: PaddingValues) {
    FormColumn(contentPadding, ArclightSpace.l) {
        onBack?.let { CircleButton(ArclightIcons.ArrowBack, "Back", it) }
        Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            Text(AddServerCopy.TITLE, style = ArclightTheme.typography.largeTitle)
            Text(AddServerCopy.MESSAGE, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
        }
        DiscoveredServers(state.isSearching, state.discovered) { onAction(AddServerAction.ChooseDiscovered(it)) }
        AddServerCopy.kinds.chunked(TILES_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
                row.forEach { kind -> SourceTile(kind, Modifier.weight(1f)) { onAction(AddServerAction.ChooseKind(kind)) } }
                repeat(TILES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SourceTile(kind: SourceKind, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(ArclightRadius.l)
    Column(
        modifier
            .clip(shape)
            .background(ArclightTheme.colors.surface)
            .border(1.dp, ArclightTheme.colors.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(ArclightSpace.l),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxs),
    ) {
        ServerLogo(kind, 42.dp)
        Text(kind.label, style = ArclightTheme.typography.bodyStrong, modifier = Modifier.padding(top = ArclightSpace.s))
        Text(kind.summary, style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted, minLines = 2, maxLines = 2)
    }
}

@Composable
private fun ConnectForm(state: AddServerState, kind: SourceKind, onAction: (AddServerAction) -> Unit, contentPadding: PaddingValues) {
    FormColumn(contentPadding, 14.dp) {
        CircleButton(ArclightIcons.ArrowBack, "Back", { onAction(AddServerAction.BackToSources) })
        Text(AddServerCopy.connectTitle(kind), style = ArclightTheme.typography.largeTitle)
        Text(
            AddServerCopy.connectMessage(kind),
            style = ArclightTheme.typography.body,
            color = ArclightTheme.colors.muted,
            modifier = Modifier.padding(bottom = ArclightSpace.s),
        )
        ServerAddressFields(
            state.address,
            onSchemeChange = { onAction(AddServerAction.SchemeChanged(it)) },
            onHostChange = { onAction(AddServerAction.HostChanged(it)) },
            onPathChange = { onAction(AddServerAction.PathChanged(it)) },
        )
        if (state.users.isNotEmpty()) ServerUsers(state.users) { onAction(AddServerAction.PickUser(it)) }
        ArclightTextField(
            value = state.username,
            onValueChange = { onAction(AddServerAction.UsernameChanged(it)) },
            label = "Username",
            placeholder = "Leave empty to pick from a list",
        )
        ArclightTextField(
            value = state.password,
            onValueChange = { onAction(AddServerAction.PasswordChanged(it)) },
            label = "Password",
            placeholder = "Optional",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isSecret = true,
        )
        state.error?.let { Text(it.userMessage, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.accent) }
        ArclightButton(
            "Connect",
            onClick = { onAction(AddServerAction.Submit) },
            modifier = Modifier.fillMaxWidth().padding(top = ArclightSpace.xs),
            enabled = state.canSubmit,
            isLoading = state.isSubmitting,
        )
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
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs), verticalAlignment = Alignment.CenterVertically) {
            if (isSearching) CircularProgressIndicator(Modifier.size(14.dp), color = ArclightTheme.colors.accent, strokeWidth = 2.dp)
            Text(
                if (isSearching) AddServerCopy.SEARCHING else AddServerCopy.FOUND,
                style = ArclightTheme.typography.secondary,
                color = ArclightTheme.colors.muted,
            )
        }
        if (servers.isNotEmpty()) {
            ListCard {
                servers.forEachIndexed { index, server ->
                    if (index > 0) ListDivider()
                    ListRow(title = server.name, subtitle = server.summary, onClick = { onChoose(server) }, leading = { ServerLogo(server.kind) })
                }
            }
        }
    }
}

private const val TILES_PER_ROW = 2
