package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.SwitchAnswer
import studio.gooofy.arclight.features.account.domain.SyncProgress
import studio.gooofy.arclight.features.account.presentation.AccountAction
import studio.gooofy.arclight.features.account.presentation.AccountActivity
import studio.gooofy.arclight.features.account.presentation.AccountCopy
import studio.gooofy.arclight.features.account.presentation.AccountState
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.account.presentation.countLabel
import studio.gooofy.arclight.features.account.presentation.masked
import studio.gooofy.arclight.features.account.presentation.percentLabel
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.account.presentation.twoLines
import studio.gooofy.arclight.features.pro.presentation.PaywallCopy
import studio.gooofy.arclight.features.pro.presentation.ProState
import studio.gooofy.arclight.features.pro.presentation.settingsValue
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.BriefToast
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.DangerRow
import studio.gooofy.arclight.ui.components.DenDialog
import studio.gooofy.arclight.ui.components.DialogLink
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.RingLabel
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val STORE_NAME = "Google Play"

private val NumberCardShape = RoundedCornerShape(26.dp)
private val LossNoteShape = RoundedCornerShape(20.dp)

@Composable
fun AccountScreen(
    viewModel: AccountViewModel,
    pro: ProState,
    onBack: () -> Unit,
    onCopy: (String) -> Unit,
    showsCopyToast: Boolean,
    onOpenPaywall: () -> Unit,
    onManageSubscription: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var copies by remember { mutableIntStateOf(0) }
    val copy: (String) -> Unit = {
        onCopy(it)
        copies++
    }
    Box(Modifier.fillMaxSize()) {
        AccountContent(state, pro, viewModel::onAction, onBack, copy, onOpenPaywall, onManageSubscription, contentPadding)
        if (showsCopyToast) BriefToast(AccountCopy.COPIED, copies, Modifier.align(Alignment.BottomCenter).padding(contentPadding))
    }
}

@Composable
private fun AccountContent(
    state: AccountState,
    pro: ProState,
    onAction: (AccountAction) -> Unit,
    onBack: () -> Unit,
    onCopy: (String) -> Unit,
    onOpenPaywall: () -> Unit,
    onManageSubscription: () -> Unit,
    contentPadding: PaddingValues,
) {
    val account = state.account
    if (account != null && state.isNew) {
        NewAccountNumber(account.number, onBack, onCopy, contentPadding) { onAction(AccountAction.SavedNumber) }
        return
    }
    SettingsPage(AccountCopy.TITLE, onBack, contentPadding) {
        if (account != null) {
            SignedInAccount(state, pro, account.number, onAction, onCopy, onOpenPaywall)
        } else if (state.isAvailable) {
            SignedOutAccount(state, pro, onAction, onOpenPaywall)
        }
        state.error?.let { AccountMessage(it.text, isError = true) }
        ProStatusGroup(pro, onOpenPaywall, onManageSubscription) {
            if (account != null) {
                SignOutRow(state) { onAction(AccountAction.SignOut(removesItems = it)) }
                ListDivider()
                DeleteAccountRow(state, pro, onManageSubscription) { onAction(AccountAction.Delete) }
            }
        }
    }
    if (state.asksAboutSwitch) SwitchAccountDialog(onAction)
}

@Composable
private fun SignedOutAccount(state: AccountState, pro: ProState, onAction: (AccountAction) -> Unit, onOpenPaywall: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        AccountMessage(AccountCopy.SIGNED_OUT_SUMMARY)
        BusyButton(AccountCopy.CREATE, state, AccountActivity.Creating, ButtonStyle.Primary) {
            if (pro.isPro) onAction(AccountAction.Create) else onOpenPaywall()
        }
        AccountNumberForm(state, AccountCopy.SIGN_IN_HEADER, ButtonStyle.Secondary, onAction, Modifier.padding(top = ArclightSpace.s))
    }
}

@Composable
internal fun AccountNumberForm(state: AccountState, label: String, style: ButtonStyle, onAction: (AccountAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        ArclightTextField(
            value = state.entry,
            onValueChange = { onAction(AccountAction.EntryChanged(it)) },
            label = label,
            placeholder = AccountCopy.ENTRY_PLACEHOLDER,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii),
            visualTransformation = GroupedCode,
        )
        BusyButton(AccountCopy.SIGN_IN, state, AccountActivity.SigningIn, style, enabled = state.canSignIn) {
            onAction(AccountAction.SignIn)
        }
    }
}

@Composable
internal fun SwitchAccountDialog(onAction: (AccountAction) -> Unit) {
    DenDialog(
        ArclightIcons.User,
        AccountCopy.SWITCH_TITLE,
        AccountCopy.SWITCH_NOTE,
        AccountCopy.SWITCH_REMOVE,
        onConfirm = { onAction(AccountAction.AnswerSwitch(SwitchAnswer.AccountOnly)) },
        onDismiss = { onAction(AccountAction.SignOut(removesItems = false)) },
        link = DialogLink(AccountCopy.SWITCH_ADD) { onAction(AccountAction.AnswerSwitch(SwitchAnswer.AddDevice)) },
    )
}

private object GroupedCode : VisualTransformation {
    override fun filter(text: AnnotatedString) = TransformedText(AnnotatedString(AccountNumber.grouped(text.text)), GroupOffsets)
}

private object GroupOffsets : OffsetMapping {
    override fun originalToTransformed(offset: Int): Int = offset + (offset - 1).coerceAtLeast(0) / AccountNumber.GROUP

    override fun transformedToOriginal(offset: Int): Int = offset - offset / (AccountNumber.GROUP + 1)
}

@Composable
private fun SignedInAccount(
    state: AccountState,
    pro: ProState,
    number: AccountNumber,
    onAction: (AccountAction) -> Unit,
    onCopy: (String) -> Unit,
    onOpenPaywall: () -> Unit,
) {
    var showsNumber by remember { mutableStateOf(false) }
    AccountNumberCard(if (showsNumber) number.formatted else number.masked, header = AccountCopy.NUMBER_HEADER) {
        ArclightButton(
            if (showsNumber) AccountCopy.HIDE else AccountCopy.SHOW,
            onClick = { showsNumber = !showsNumber },
            style = ButtonStyle.Secondary,
            isCompact = true,
        )
        CopyNumberButton(number, onCopy)
    }
    SettingsGroup(header = AccountCopy.SYNC_HEADER, footer = AccountCopy.SYNC_NOTE) {
        SyncGroup.entries.forEachIndexed { index, group ->
            if (index > 0) ListDivider()
            SyncRow(group, state, pro, onAction, onOpenPaywall)
        }
    }
    SettingsGroup {
        when (val progress = state.syncProgress) {
            null -> SyncNowRow { if (pro.isPro) onAction(AccountAction.SyncNow) else onOpenPaywall() }
            else -> SyncProgressRow(progress)
        }
    }
}

private val SyncGroup.icon: ImageVector
    get() = when (this) {
        SyncGroup.Servers -> ArclightIcons.Server
        SyncGroup.Trakt -> ArclightIcons.Trakt
        SyncGroup.Home -> ArclightIcons.Home
        SyncGroup.Appearance -> ArclightIcons.Palette
        SyncGroup.Playback -> ArclightIcons.Play
        SyncGroup.Subtitles -> ArclightIcons.Cc
    }

@Composable
private fun SyncNowRow(onClick: () -> Unit) {
    ListRow(AccountCopy.SYNC_NOW, subtitle = AccountCopy.SYNC_NOW_DETAIL, icon = ArclightIcons.Sync, showsChevron = false, onClick = onClick)
}

@Composable
private fun SyncProgressRow(progress: SyncProgress) {
    ListRow(
        AccountCopy.SYNCING,
        subtitle = progress.countLabel,
        showsChevron = false,
        leading = { RingLabel(progress.percentLabel, Modifier.size(SyncRingSize), progress = progress.fraction) },
    )
}

private val SyncRingSize = 40.dp

@Composable
private fun SyncRow(
    group: SyncGroup,
    state: AccountState,
    pro: ProState,
    onAction: (AccountAction) -> Unit,
    onOpenPaywall: () -> Unit,
) {
    ToggleRow(
        group.title,
        checked = pro.isPro && group in state.syncGroups,
        onCheckedChange = { enabled -> if (pro.isPro) onAction(AccountAction.SetSync(group, enabled)) else onOpenPaywall() },
        icon = group.icon,
    )
}

@Composable
private fun NewAccountNumber(
    number: AccountNumber,
    onBack: () -> Unit,
    onCopy: (String) -> Unit,
    contentPadding: PaddingValues,
    onSaved: () -> Unit,
) {
    val colors = ArclightTheme.colors
    SettingsPage(AccountCopy.NEW_TITLE, onBack, contentPadding) {
        Text(
            AccountCopy.NEW_SUMMARY,
            style = ArclightTheme.typography.body,
            color = colors.muted,
            modifier = Modifier.padding(horizontal = ArclightSpace.xl - ArclightSpace.l),
        )
        AccountNumberCard(number.twoLines) { CopyNumberButton(number, onCopy) }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Bold)) { append(AccountCopy.LOSS_LEAD) }
                append(" " + AccountCopy.lossNote(STORE_NAME))
            },
            style = ArclightTheme.typography.secondary,
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.accent.copy(alpha = 0.11f), LossNoteShape)
                .padding(horizontal = ArclightSpace.m, vertical = 14.dp),
        )
        ArclightButton(AccountCopy.SAVED, onClick = onSaved, modifier = Modifier.fillMaxWidth().padding(top = ArclightSpace.xxs))
    }
}

@Composable
private fun AccountNumberCard(number: String, header: String? = null, buttons: @Composable () -> Unit) {
    val colors = ArclightTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, NumberCardShape)
            .border(1.5.dp, colors.accent.copy(alpha = 0.45f), NumberCardShape)
            .padding(horizontal = ArclightSpace.l, vertical = ArclightSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        header?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted, modifier = Modifier.padding(bottom = 10.dp)) }
        SelectionContainer {
            Text(
                number,
                style = ArclightTheme.typography.title.copy(letterSpacing = 1.sp, fontFeatureSettings = "tnum"),
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
        Row(Modifier.padding(top = ArclightSpace.l), horizontalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
    }
}

@Composable
private fun CopyNumberButton(number: AccountNumber, onCopy: (String) -> Unit) {
    ArclightButton(AccountCopy.COPY, onClick = { onCopy(number.code) }, style = ButtonStyle.Secondary, isCompact = true)
}

@Composable
private fun ProStatusGroup(pro: ProState, onOpenPaywall: () -> Unit, onManageSubscription: () -> Unit, extra: @Composable () -> Unit) {
    SettingsGroup {
        if (pro.isAvailable) {
            val status = pro.status
            ListRow(
                PaywallCopy.TITLE,
                icon = ArclightIcons.Sparkle,
                value = pro.settingsValue,
                showsChevron = !status.isLifetime,
                onClick = when {
                    status.isLifetime -> null
                    status.isActive -> onManageSubscription
                    else -> onOpenPaywall
                },
            )
            ListDivider()
        }
        extra()
    }
}

@Composable
private fun SignOutRow(state: AccountState, onSignOut: (Boolean) -> Unit) {
    var confirms by remember { mutableStateOf(false) }
    val signOut = { removesItems: Boolean ->
        confirms = false
        onSignOut(removesItems)
    }
    DangerRow(
        AccountCopy.SIGN_OUT,
        enabled = !state.isBusy,
        isLoading = state.activity == AccountActivity.SigningOut,
    ) { confirms = true }
    if (confirms) {
        DenDialog(
            ArclightIcons.User,
            AccountCopy.SIGN_OUT + "?",
            AccountCopy.SIGN_OUT_NOTE,
            AccountCopy.SIGN_OUT_REMOVE,
            onConfirm = { signOut(true) },
            onDismiss = { confirms = false },
            link = DialogLink(AccountCopy.SIGN_OUT_KEEP) { signOut(false) },
        )
    }
}

@Composable
private fun DeleteAccountRow(state: AccountState, pro: ProState, onManageSubscription: () -> Unit, onDelete: () -> Unit) {
    var confirms by remember { mutableStateOf(false) }
    val renews = pro.status.renews
    DangerRow(
        AccountCopy.DELETE,
        enabled = !state.isBusy,
        isLoading = state.activity == AccountActivity.Deleting,
    ) { confirms = true }
    if (confirms) {
        DenDialog(
            ArclightIcons.Trash,
            AccountCopy.DELETE + "?",
            AccountCopy.deleteMessage(isPro = pro.status.isActive, renews = renews),
            AccountCopy.DELETE_CONFIRM,
            onConfirm = {
                confirms = false
                onDelete()
            },
            onDismiss = { confirms = false },
            link = DialogLink(PaywallCopy.MANAGE, onManageSubscription).takeIf { renews },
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
        text = title,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        style = style,
        enabled = enabled && !state.isBusy,
        isLoading = state.activity == activity,
    )
}

@Composable
internal fun AccountMessage(text: String, isError: Boolean = false) {
    Text(
        text,
        style = ArclightTheme.typography.secondary,
        color = if (isError) ArclightTheme.colors.accent else ArclightTheme.colors.muted,
        modifier = Modifier.padding(horizontal = ArclightSpace.xxs),
    )
}
