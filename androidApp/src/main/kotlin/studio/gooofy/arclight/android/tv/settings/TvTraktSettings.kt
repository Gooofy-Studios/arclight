package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.TvButton
import studio.gooofy.arclight.android.tv.TvLoading
import studio.gooofy.arclight.android.tv.TvPanel
import studio.gooofy.arclight.android.tv.TvQrCode
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.entersAt
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.features.trakt.presentation.text
import studio.gooofy.arclight.features.trakt.domain.SignInCode
import studio.gooofy.arclight.features.trakt.presentation.TraktAction
import studio.gooofy.arclight.features.trakt.presentation.TraktCopy
import studio.gooofy.arclight.features.trakt.presentation.TraktState
import studio.gooofy.arclight.features.trakt.presentation.TraktViewModel
import studio.gooofy.arclight.features.trakt.presentation.statusLabel
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun TvTraktSettings(viewModel: TraktViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val connect = { viewModel.onAction(TraktAction.ConnectWithCode) }
    SettingsPage(TraktCopy.TITLE) {
        when {
            state.isConnected -> ConnectedTrakt(state, connect, viewModel::onAction)
            state.isAvailable -> SettingsGroup(footer = TraktCopy.SUMMARY) { SettingRow(TraktCopy.CONNECT, connect, icon = ArclightIcons.Trakt, opens = true) }
            else -> SettingRow(TraktCopy.TITLE, subtitle = TraktCopy.UNAVAILABLE, icon = ArclightIcons.Trakt)
        }
        state.error?.let { SettingsNote(it.text, Modifier.padding(horizontal = 15.dp), isError = true) }
        SettingsNote("${TraktCopy.PROFILE_NOTE} ${TraktCopy.ATTRIBUTION}", Modifier.padding(horizontal = 15.dp))
    }
    if (state.isConnecting) TraktCodePanel(state.code) { viewModel.onAction(TraktAction.SignInCancelled) }
}

@Composable
private fun ConnectedTrakt(state: TraktState, onConnect: () -> Unit, onAction: (TraktAction) -> Unit) {
    val options = state.options
    SettingsGroup(TraktCopy.ACCOUNT_HEADER) {
        SettingRow(state.username.orEmpty(), { if (state.needsReconnect) onConnect() }, subtitle = state.statusLabel(), value = TraktCopy.RECONNECT.takeIf { state.needsReconnect }, icon = ArclightIcons.Trakt, focusKey = "account")
        DangerRow(TraktCopy.DISCONNECT, TraktCopy.DISCONNECT_TITLE, TraktCopy.DISCONNECT_NOTE, TraktCopy.DISCONNECT) { onAction(TraktAction.Disconnect) }
    }
    SettingsGroup(TraktCopy.SYNC_HEADER, TraktCopy.SYNC_NOTE) {
        SwitchRow(TraktCopy.SENDS, options.sendsPlays, { onAction(TraktAction.SetSendsPlays(it)) }, TraktCopy.SENDS_DETAIL)
        if (options.sendsPlays) SwitchRow(TraktCopy.SENDS_MARKED, options.sendsMarked, { onAction(TraktAction.SetSendsMarked(it)) }, TraktCopy.SENDS_MARKED_DETAIL)
        SwitchRow(TraktCopy.RECEIVES, options.receivesPlays, { onAction(TraktAction.SetReceivesPlays(it)) }, TraktCopy.RECEIVES_DETAIL)
        SettingRow(TraktCopy.SYNC_NOW, { onAction(TraktAction.SyncNow) }, subtitle = TraktCopy.SYNC_NOW_DETAIL, icon = ArclightIcons.Sync, enabled = state.canSyncNow)
    }
}

@Composable
private fun TraktCodePanel(code: SignInCode?, onClose: () -> Unit) {
    val entry = rememberEntry()
    TvPanel(TraktCopy.CONNECT, entry, onClose, code?.let { "Scan this with your phone, or open ${it.address}, then enter the code." }) {
        if (code == null) TvLoading(rememberEntry(), Modifier.padding(vertical = 40.dp).fillMaxWidth())
        else {
            TvQrCode(code.url, 200.dp, Modifier.padding(vertical = 18.dp))
            Text(code.code, style = TvText.key.copy(fontSize = 32.sp, letterSpacing = 3.sp))
            SettingsNote("This page updates by itself once you approve it.", Modifier.padding(top = 8.dp))
        }
        TvButton("Cancel", onClose, Modifier.padding(top = 18.dp).entersAt(entry), isPrimary = false)
    }
}

private val SignInCode.address: String get() = url.substringAfter("://")
