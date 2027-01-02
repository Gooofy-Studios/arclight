package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.android.tv.setup.PhoneSetupInvite
import studio.gooofy.arclight.android.tv.setup.TvTypeOnPhone
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerCopy
import studio.gooofy.arclight.features.sources.presentation.AddServerState
import studio.gooofy.arclight.ui.components.Avatar
import studio.gooofy.arclight.ui.components.GlowingCaret
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val FormWidth = 320.dp
private val PanelWidth = 487.dp
private val PanelTop = 117.dp

private enum class ConnectField(val label: String, val hint: String) {
    Address("Server address", "192.168.1.20:8096"),
    Username("Username", "Leave empty to pick from a list"),
    Password("Password", "Optional"),
}

@Composable
fun TvConnectScreen(state: AddServerState, kind: SourceKind, invite: PhoneSetupInvite?, onAction: (AddServerAction) -> Unit) {
    val isFound = remember { state.address.isComplete }
    var field by rememberSaveable { mutableStateOf(if (isFound) ConnectField.Username else ConnectField.Address) }
    val entry = rememberEntry()
    TvPage(entry) {
        TvHeading(AddServerCopy.connectTitle(kind), state.address.host.takeIf { isFound }, Modifier.padding(start = TvSpace.edge, top = TvSpace.top))
        ConnectForm(
            state,
            ConnectField.entries.filter { !isFound || it != ConnectField.Address },
            field,
            onEdit = {
                field = it
                entry.requestFocus()
            },
            onConnect = { onAction(AddServerAction.Submit) },
            Modifier.padding(start = TvSpace.edge, top = PanelTop).width(FormWidth),
        )
        if (invite != null && state.error == null) TvTypeOnPhone(invite, Modifier.align(Alignment.BottomStart).padding(start = TvSpace.edge, bottom = TvSpace.top))
        val panel = Modifier.align(Alignment.TopEnd).padding(top = PanelTop, end = TvSpace.edge).width(PanelWidth)
        if (state.users.isNotEmpty()) {
            UserList(state.users, entry, panel) { user ->
                field = ConnectField.Password
                onAction(AddServerAction.PickUser(user))
            }
        } else {
            TvKeyboard(state.text(field), { onAction(field.change(it)) }, TvKeyboardKind.Full, PanelWidth, 46.dp, entry, panel)
        }
    }
}

@Composable
private fun ConnectForm(state: AddServerState, fields: List<ConnectField>, active: ConnectField, onEdit: (ConnectField) -> Unit, onConnect: () -> Unit, modifier: Modifier) {
    var showsPassword by remember { mutableStateOf(false) }
    Column(modifier, Arrangement.spacedBy(14.dp)) {
        fields.forEach { field ->
            val isHidden = field == ConnectField.Password && !showsPassword
            val text = state.text(field).let { if (isHidden) it.asSecret() else it }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(field.label, Modifier.padding(start = 6.dp), style = TvText.chip, color = ArclightTheme.colors.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(text, field.hint, field == active, Modifier.weight(1f)) { onEdit(field) }
                    if (field == ConnectField.Password) RevealButton(showsPassword) { showsPassword = !showsPassword }
                }
            }
        }
        state.error?.let { Text(it.userMessage, style = TvText.detail, color = ArclightTheme.colors.accent) }
        TvButton("Connect", onConnect, Modifier.fillMaxWidth().focusProperties { down = FocusRequester.Cancel }, enabled = state.canSubmit, isLoading = state.isSubmitting)
    }
}

@Composable
private fun Field(text: String, hint: String, isActive: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TvPressable(
        onClick,
        ArclightRadius.pill,
        modifier.height(42.dp).then(if (isActive) Modifier.border(2.dp, colors.accent, CircleShape) else Modifier),
        container = colors.raised,
        focusedContainer = colors.raised,
        contentAlignment = Alignment.CenterStart,
    ) { _ ->
        TvFieldText(text, hint, isActive, Modifier.padding(horizontal = 18.dp))
    }
}

@Composable
fun TvFieldText(text: String, hint: String, isActive: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(3.dp), Alignment.CenterVertically) {
        if (text.isNotEmpty()) Text(text, Modifier.weight(1f, fill = false), style = ArclightTheme.typography.body, maxLines = 1, overflow = TextOverflow.StartEllipsis)
        if (isActive) GlowingCaret(2.dp, 19.dp)
        if (text.isEmpty()) Text(hint, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RevealButton(isShown: Boolean, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, ArclightRadius.pill, Modifier.size(42.dp), container = colors.raised) { isFocused ->
        Icon(
            if (isShown) ArclightIcons.Eye else ArclightIcons.EyeOpen,
            if (isShown) "Hide password" else "Show password",
            Modifier.size(17.dp),
            tint = if (isFocused) colors.onAccent else colors.muted,
        )
    }
}

@Composable
private fun UserList(users: List<ServerUser>, entry: FocusRequester, modifier: Modifier, onPick: (ServerUser) -> Unit) {
    TvPage(entry, modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TvSectionTitle("Who's signing in?")
            LazyColumn(contentPadding = PaddingValues(vertical = TvSpace.ring), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(users, key = { _, user -> user.id }) { index, user ->
                    TvListRow(user.name, { onPick(user) }, Modifier.fillMaxWidth().entersAt(entry, index == 0), "Needs a password".takeIf { user.hasPassword }) { Avatar(user.name, size = 30.dp) }
                }
            }
        }
    }
}

private fun AddServerState.text(field: ConnectField): String = when (field) {
    ConnectField.Address -> address.host
    ConnectField.Username -> username
    ConnectField.Password -> password
}

private fun ConnectField.change(text: String): AddServerAction = when (this) {
    ConnectField.Address -> AddServerAction.HostChanged(text)
    ConnectField.Username -> AddServerAction.UsernameChanged(text)
    ConnectField.Password -> AddServerAction.PasswordChanged(text)
}
