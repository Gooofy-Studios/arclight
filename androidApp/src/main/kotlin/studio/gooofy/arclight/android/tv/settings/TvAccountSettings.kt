package studio.gooofy.arclight.android.tv.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.PLAY_SUBSCRIPTIONS_URL
import studio.gooofy.arclight.android.tv.TvButton
import studio.gooofy.arclight.android.tv.TvQrPanel
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.TvTextPanel
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.SwitchAnswer
import studio.gooofy.arclight.features.account.presentation.AccountAction
import studio.gooofy.arclight.features.account.presentation.AccountActivity
import studio.gooofy.arclight.features.account.presentation.AccountCopy
import studio.gooofy.arclight.features.account.presentation.AccountState
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.account.presentation.countLabel
import studio.gooofy.arclight.features.account.presentation.masked
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.pro.presentation.PaywallCopy
import studio.gooofy.arclight.features.pro.presentation.ProState
import studio.gooofy.arclight.features.pro.presentation.settingsValue
import studio.gooofy.arclight.ui.icon
import studio.gooofy.arclight.ui.theme.ArclightIcons

private const val STORE_NAME = "Google Play"

@Composable
fun TvAccountSettings(viewModel: AccountViewModel, pro: ProState, onOpenPaywall: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account = state.account
    if (account != null && state.isNew) {
        NewAccountNumber(account.number) { viewModel.onAction(AccountAction.SavedNumber) }
        return
    }
    SettingsPage(AccountCopy.TITLE) {
        if (account != null) SignedInAccount(state, pro, account.number, viewModel::onAction, onOpenPaywall)
        else if (state.isAvailable) SignedOutAccount(state, pro, viewModel::onAction, onOpenPaywall)
        state.error?.let { SettingsNote(it.text, Modifier.padding(horizontal = 15.dp), isError = true) }
        SettingsGroup {
            if (pro.isAvailable) ProRow(pro, onOpenPaywall)
            if (account != null) {
                SignOutRow(state, viewModel::onAction)
                DangerRow(
                    AccountCopy.DELETE,
                    AccountCopy.DELETE + "?",
                    AccountCopy.deleteMessage(isPro = pro.status.isActive, renews = pro.status.renews),
                    AccountCopy.DELETE_CONFIRM,
                    enabled = !state.isBusy,
                    value = "Deleting".takeIf { state.activity == AccountActivity.Deleting },
                ) { viewModel.onAction(AccountAction.Delete) }
            }
        }
    }
    if (state.asksAboutSwitch) TvSwitchAccountPanel(viewModel::onAction)
}

@Composable
private fun NewAccountNumber(number: AccountNumber, onSaved: () -> Unit) {
    SettingsPage(AccountCopy.NEW_TITLE) {
        SettingsNote(AccountCopy.NEW_SUMMARY)
        Text(number.formatted, style = TvText.key.copy(fontSize = 32.sp, letterSpacing = 2.sp))
        SettingsNote("${AccountCopy.LOSS_LEAD} ${AccountCopy.lossNote(STORE_NAME)}")
        TvButton(AccountCopy.SAVED, onSaved)
    }
}

@Composable
private fun SignedOutAccount(state: AccountState, pro: ProState, onAction: (AccountAction) -> Unit, onOpenPaywall: () -> Unit) {
    var entersNumber by remember { mutableStateOf(false) }
    SettingsNote(AccountCopy.SIGNED_OUT_SUMMARY, Modifier.padding(horizontal = 15.dp))
    SettingsGroup {
        SettingRow(
            AccountCopy.CREATE,
            { if (pro.isPro) onAction(AccountAction.Create) else onOpenPaywall() },
            value = "Creating".takeIf { state.activity == AccountActivity.Creating },
            icon = ArclightIcons.Plus,
            enabled = !state.isBusy,
        )
        SettingRow(PaywallCopy.ENTER_ACCOUNT, { entersNumber = true }, subtitle = AccountCopy.SIGN_IN_HEADER, icon = ArclightIcons.Key, enabled = !state.isBusy)
    }
    if (entersNumber) TvAccountNumberPanel(state, onAction) { entersNumber = false }
}

@Composable
private fun SignedInAccount(state: AccountState, pro: ProState, number: AccountNumber, onAction: (AccountAction) -> Unit, onOpenPaywall: () -> Unit) {
    var showsNumber by remember { mutableStateOf(false) }
    SettingsGroup {
        SettingRow(
            AccountCopy.NUMBER_HEADER,
            { showsNumber = !showsNumber },
            subtitle = if (showsNumber) number.formatted else number.masked,
            value = if (showsNumber) AccountCopy.HIDE else AccountCopy.SHOW,
            icon = ArclightIcons.Key,
        )
    }
    SettingsGroup(AccountCopy.SYNC_HEADER, AccountCopy.SYNC_NOTE) {
        SyncGroup.entries.forEach { group ->
            SwitchRow(group.title, pro.isPro && group in state.syncGroups, { if (pro.isPro) onAction(AccountAction.SetSync(group, it)) else onOpenPaywall() }, icon = group.icon)
        }
        val progress = state.syncProgress
        SettingRow(
            AccountCopy.SYNC_NOW,
            { if (!pro.isPro) onOpenPaywall() else if (progress == null) onAction(AccountAction.SyncNow) },
            subtitle = progress?.let { "${AccountCopy.SYNCING}, ${it.countLabel}" } ?: AccountCopy.SYNC_NOW_DETAIL,
            icon = ArclightIcons.Sync,
        )
    }
}

@Composable
private fun ProRow(pro: ProState, onOpenPaywall: () -> Unit) {
    var managesPlan by remember { mutableStateOf(false) }
    val status = pro.status
    SettingRow(
        PaywallCopy.TITLE,
        {
            if (!status.isActive) onOpenPaywall()
            else if (!status.isLifetime) managesPlan = true
        },
        value = pro.settingsValue,
        icon = ArclightIcons.Sparkle,
        opens = !status.isLifetime,
    )
    if (managesPlan) TvQrPanel(PaywallCopy.MANAGE, PLAY_SUBSCRIPTIONS_URL) { managesPlan = false }
}

@Composable
private fun SignOutRow(state: AccountState, onAction: (AccountAction) -> Unit) {
    var asks by remember { mutableStateOf(false) }
    SettingRow(AccountCopy.SIGN_OUT, { asks = true }, value = "Signing out".takeIf { state.activity == AccountActivity.SigningOut }, enabled = !state.isBusy)
    if (asks) {
        ConfirmPanel(AccountCopy.SIGN_OUT + "?", AccountCopy.SIGN_OUT_NOTE, listOf(AccountCopy.SIGN_OUT_KEEP, AccountCopy.SIGN_OUT_REMOVE), { asks = false }) { answer ->
            asks = false
            onAction(AccountAction.SignOut(removesItems = answer == 1))
        }
    }
}

@Composable
fun TvSwitchAccountPanel(onAction: (AccountAction) -> Unit) {
    ConfirmPanel(
        AccountCopy.SWITCH_TITLE,
        AccountCopy.SWITCH_NOTE,
        listOf(AccountCopy.SWITCH_ADD, AccountCopy.SWITCH_REMOVE),
        { onAction(AccountAction.SignOut(removesItems = false)) },
        cancel = "Cancel and sign out",
    ) { answer -> onAction(AccountAction.AnswerSwitch(if (answer == 0) SwitchAnswer.AddDevice else SwitchAnswer.AccountOnly)) }
}

@Composable
fun TvAccountNumberPanel(state: AccountState, onAction: (AccountAction) -> Unit, onClose: () -> Unit) {
    LaunchedEffect(state.account) { if (state.account != null) onClose() }
    TvTextPanel(
        PaywallCopy.ENTER_ACCOUNT,
        AccountCopy.ENTRY_PLACEHOLDER,
        AccountCopy.SIGN_IN,
        onClose,
        state.error?.text ?: "On a device you already use, your number is in Settings, under Account and sync.",
        isLoading = state.activity == AccountActivity.SigningIn,
        format = { AccountNumber.grouped(AccountNumber.typed(it)) },
        isComplete = { AccountNumber.parse(it) != null },
    ) {
        onAction(AccountAction.EntryChanged(it))
        onAction(AccountAction.SignIn)
    }
}
