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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import studio.gooofy.arclight.features.trakt.presentation.TraktAction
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
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun TraktScreen(
    state: TraktState,
    isPro: Boolean,
    onConnect: () -> Unit,
    onAction: (TraktAction) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    SettingsPage(TraktCopy.TITLE, onBack, contentPadding) {
        if (state.isConnected) ConnectedTrakt(state, isPro, onConnect, onAction) else DisconnectedTrakt(state, onConnect)
        TraktDetails(state.isConnected)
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
private fun ConnectedTrakt(state: TraktState, isPro: Boolean, onConnect: () -> Unit, onAction: (TraktAction) -> Unit) {
    if (state.needsReconnect) ConnectButton(TraktCopy.RECONNECT, state, onConnect)
    SettingsGroup(header = TraktCopy.ACCOUNT_HEADER) {
        ListRow(state.username.orEmpty(), subtitle = state.statusLabel(isPro), icon = ArclightIcons.Trakt, showsChevron = false)
        ListDivider()
        DisconnectRow { onAction(TraktAction.Disconnect) }
    }
    TraktSync(state, isPro, onAction)
}

@Composable
private fun TraktSync(state: TraktState, isPro: Boolean, onAction: (TraktAction) -> Unit) {
    val options = state.options
    SettingsGroup(header = TraktCopy.SYNC_HEADER, footer = TraktCopy.SYNC_NOTE) {
        ToggleRow(TraktCopy.SENDS, options.sendsPlays, { onAction(TraktAction.SetSendsPlays(it)) }, TraktCopy.SENDS_DETAIL)
        ListDivider()
        if (options.sendsPlays) {
            ToggleRow(TraktCopy.SENDS_MARKED, options.sendsMarked, { onAction(TraktAction.SetSendsMarked(it)) }, TraktCopy.SENDS_MARKED_DETAIL)
            ListDivider()
        }
        ToggleRow(TraktCopy.RECEIVES, options.receivesPlays, { onAction(TraktAction.SetReceivesPlays(it)) }, TraktCopy.RECEIVES_DETAIL)
        ListDivider()
        SyncNowRow(isEnabled = isPro && state.canSyncNow) { onAction(TraktAction.SyncNow) }
    }
}

@Composable
private fun SyncNowRow(isEnabled: Boolean, onClick: () -> Unit) {
    ListRow(
        TraktCopy.SYNC_NOW,
        modifier = Modifier.alpha(if (isEnabled) 1f else DISABLED_ALPHA),
        subtitle = TraktCopy.SYNC_NOW_DETAIL,
        icon = ArclightIcons.Sync,
        showsChevron = false,
        onClick = onClick.takeIf { isEnabled },
    )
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
private fun TraktDetails(isConnected: Boolean) {
    SettingsGroup(header = TraktCopy.HISTORY_HEADER, footer = if (isConnected) TraktCopy.PROFILE_NOTE else TraktCopy.NOTES) {
        if (!isConnected) {
            Detail(TraktCopy.SENT, TraktCopy.SENT_DETAIL, ArclightIcons.Check)
            ListDivider()
            Detail(TraktCopy.RECEIVED, TraktCopy.RECEIVED_DETAIL, ArclightIcons.Trakt)
            ListDivider()
        }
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

private const val DISABLED_ALPHA = 0.5f
