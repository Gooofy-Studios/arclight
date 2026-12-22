package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import studio.gooofy.arclight.features.trakt.presentation.TraktCopy
import studio.gooofy.arclight.features.trakt.presentation.TraktState
import studio.gooofy.arclight.features.trakt.presentation.statusLabel
import studio.gooofy.arclight.features.trakt.presentation.text
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.DangerRow
import studio.gooofy.arclight.ui.components.DenDialog
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun TraktScreen(
    state: TraktState,
    isPro: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    SettingsPage(TraktCopy.TITLE, onBack, contentPadding) {
        if (state.isConnected) ConnectedTrakt(state, isPro, onConnect, onDisconnect) else DisconnectedTrakt(state, onConnect)
        TraktDetails()
    }
}

@Composable
private fun DisconnectedTrakt(state: TraktState, onConnect: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        TraktMessage(if (state.isAvailable) TraktCopy.SUMMARY else TraktCopy.UNAVAILABLE)
        if (state.isAvailable) ConnectButton(TraktCopy.CONNECT, state, onConnect)
    }
}

@Composable
private fun ConnectedTrakt(state: TraktState, isPro: Boolean, onConnect: () -> Unit, onDisconnect: () -> Unit) {
    if (state.needsReconnect) ConnectButton(TraktCopy.RECONNECT, state, onConnect)
    SettingsGroup(header = TraktCopy.ACCOUNT_HEADER) {
        ListRow(state.username.orEmpty(), subtitle = state.statusLabel(isPro), icon = ArclightIcons.Trakt, showsChevron = false)
        ListDivider()
        DisconnectRow(onDisconnect)
    }
}

@Composable
private fun ConnectButton(title: String, state: TraktState, onConnect: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        ArclightButton(
            if (state.isConnecting) TraktCopy.CONNECTING else title,
            onClick = onConnect,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isConnecting,
        )
        state.error?.let { TraktMessage(it.text, isError = true) }
    }
}

@Composable
private fun DisconnectRow(onDisconnect: () -> Unit) {
    var confirms by remember { mutableStateOf(false) }
    DangerRow(TraktCopy.DISCONNECT) { confirms = true }
    if (confirms) {
        DenDialog(
            ArclightIcons.Trakt,
            TraktCopy.DISCONNECT_TITLE,
            TraktCopy.DISCONNECT_NOTE,
            TraktCopy.DISCONNECT,
            onConfirm = {
                confirms = false
                onDisconnect()
            },
            onDismiss = { confirms = false },
        )
    }
}

@Composable
private fun TraktDetails() {
    SettingsGroup(header = TraktCopy.HISTORY_HEADER, footer = TraktCopy.NOTES) {
        Detail(TraktCopy.SENT, TraktCopy.SENT_DETAIL, ArclightIcons.Check)
        ListDivider()
        Detail(TraktCopy.RECEIVED, TraktCopy.RECEIVED_DETAIL, ArclightIcons.Trakt)
        ListDivider()
        Detail(TraktCopy.UNWATCHED, TraktCopy.UNWATCHED_DETAIL, ArclightIcons.X)
        ListDivider()
        Detail(TraktCopy.LISTS, TraktCopy.LISTS_DETAIL, ArclightIcons.Layout)
    }
    TraktMessage(TraktCopy.ATTRIBUTION)
}

@Composable
private fun Detail(title: String, subtitle: String, icon: ImageVector) {
    ListRow(title, subtitle = subtitle, icon = icon, showsChevron = false)
}

@Composable
private fun TraktMessage(text: String, isError: Boolean = false) {
    Text(
        text,
        style = ArclightTheme.typography.secondary,
        color = if (isError) ArclightTheme.colors.accent else ArclightTheme.colors.muted,
        modifier = Modifier.padding(horizontal = ArclightSpace.xxs),
    )
}
