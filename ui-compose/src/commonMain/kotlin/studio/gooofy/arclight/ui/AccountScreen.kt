package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.presentation.AccountAction
import studio.gooofy.arclight.features.account.presentation.AccountActivity
import studio.gooofy.arclight.features.account.presentation.AccountCopy
import studio.gooofy.arclight.features.account.presentation.AccountState
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.account.presentation.buttonLabel
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun AccountScreen(viewModel: AccountViewModel, onBack: () -> Unit, onCopy: (String) -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle(AccountCopy.TITLE, onBack = onBack)
        Column(Modifier.padding(horizontal = ArclightSpace.l), verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
            val account = state.account
            if (account != null) SignedInAccount(state, account.number, viewModel::onAction, onCopy) else SignedOutAccount(state, viewModel::onAction)
            state.error?.let { AccountMessage(it.text, isError = true) }
        }
    }
}

@Composable
private fun SignedOutAccount(state: AccountState, onAction: (AccountAction) -> Unit) {
    AccountMessage(AccountCopy.SIGNED_OUT_SUMMARY)
    BusyButton(AccountCopy.CREATE, state, AccountActivity.Creating, ButtonStyle.Primary) { onAction(AccountAction.Create) }
    ArclightTextField(
        value = state.entry,
        onValueChange = { onAction(AccountAction.EntryChanged(it)) },
        label = AccountCopy.SIGN_IN_HEADER,
        modifier = Modifier.padding(top = ArclightSpace.s),
        placeholder = AccountCopy.ENTRY_PLACEHOLDER,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    BusyButton(AccountCopy.SIGN_IN, state, AccountActivity.SigningIn, ButtonStyle.Secondary, enabled = state.canSignIn) {
        onAction(AccountAction.SignIn)
    }
}

@Composable
private fun SignedInAccount(state: AccountState, number: AccountNumber, onAction: (AccountAction) -> Unit, onCopy: (String) -> Unit) {
    var confirmsSignOut by remember { mutableStateOf(false) }
    Column {
        FieldLabel(AccountCopy.NUMBER_HEADER)
        Text(
            number.formatted,
            style = ArclightTheme.typography.title,
            modifier = Modifier.fillMaxWidth()
                .background(ArclightTheme.colors.surface, RoundedCornerShape(ArclightRadius.l))
                .padding(ArclightSpace.l),
        )
    }
    AccountMessage(if (state.isNew) AccountCopy.SAVE_NOTE else AccountCopy.SIGNED_IN_NOTE)
    ArclightButton(AccountCopy.COPY, onClick = { onCopy(number.digits) }, modifier = Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
    BusyButton(AccountCopy.SIGN_OUT, state, AccountActivity.SigningOut, ButtonStyle.Ghost) { confirmsSignOut = true }
    if (confirmsSignOut) {
        AlertDialog(
            onDismissRequest = { confirmsSignOut = false },
            title = { Text(AccountCopy.SIGN_OUT) },
            text = { Text(AccountCopy.SIGN_OUT_NOTE) },
            confirmButton = {
                TextButton(onClick = { confirmsSignOut = false; onAction(AccountAction.SignOut) }) { Text(AccountCopy.SIGN_OUT) }
            },
        )
    }
}

@Composable
private fun BusyButton(
    title: String,
    state: AccountState,
    activity: AccountActivity,
    style: ButtonStyle,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ArclightButton(
        text = if (state.activity == activity) state.buttonLabel else title,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        style = style,
        enabled = enabled && !state.isBusy,
    )
}

@Composable
private fun AccountMessage(text: String, isError: Boolean = false) {
    Text(
        text,
        style = ArclightTheme.typography.secondary,
        color = if (isError) ArclightTheme.colors.accent else ArclightTheme.colors.muted,
        modifier = Modifier.padding(horizontal = ArclightSpace.xxs),
    )
}
