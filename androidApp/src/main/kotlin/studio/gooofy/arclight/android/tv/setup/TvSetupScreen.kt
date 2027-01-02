package studio.gooofy.arclight.android.tv.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.TvButton
import studio.gooofy.arclight.android.tv.TvLoading
import studio.gooofy.arclight.android.tv.TvPage
import studio.gooofy.arclight.android.tv.TvQrCode
import studio.gooofy.arclight.android.tv.TvSpace
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.entersAt
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.android.tv.settings.TvAccountNumberPanel
import studio.gooofy.arclight.android.tv.settings.TvSwitchAccountPanel
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.account.presentation.WelcomeAction
import studio.gooofy.arclight.features.account.presentation.WelcomeCopy
import studio.gooofy.arclight.features.account.presentation.WelcomeProblem
import studio.gooofy.arclight.features.account.presentation.WelcomeStep
import studio.gooofy.arclight.features.account.presentation.WelcomeViewModel
import studio.gooofy.arclight.features.account.presentation.fix
import studio.gooofy.arclight.features.account.presentation.message
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val TextWidth = 400.dp
private val QrSize = 248.dp
private val ButtonWidth = 280.dp

@Composable
fun TvSetupScreen(
    invite: PhoneSetupInvite?,
    servers: List<String>,
    viewModel: WelcomeViewModel,
    accountViewModel: AccountViewModel,
    isPro: Boolean,
    onAddServer: () -> Unit,
    onOpenPaywall: () -> Unit,
    onFinished: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    val entry = rememberEntry()
    val problem = state.problem.takeIf { state.step == WelcomeStep.Stuck }
    LaunchedEffect(servers.isEmpty(), state.step) { entry.requestFocus() }
    TvPage(entry) {
        Wordmark(Modifier.padding(start = TvSpace.edge, top = TvSpace.top), height = 34.dp)
        Column(Modifier.align(Alignment.CenterStart).padding(start = TvSpace.edge).width(TextWidth), Arrangement.spacedBy(14.dp)) {
            when {
                servers.isNotEmpty() -> Ready(servers, entry, onFinished, onAddServer)
                state.step == WelcomeStep.Fetching -> {
                    SetupHeading(WelcomeCopy.FETCHING_TITLE, WelcomeCopy.FETCHING_MESSAGE)
                    TvLoading(entry)
                }
                problem != null -> Problem(problem, entry, onAddServer) { if (problem == WelcomeProblem.NeedsPro && !isPro) onOpenPaywall() else viewModel.onAction(WelcomeAction.Retry) }
                else -> Start(invite != null, state.offersSignIn, entry, onAddServer) { viewModel.onAction(WelcomeAction.EnterNumber) }
            }
        }
        invite?.let { Invite(it, Modifier.align(Alignment.CenterEnd).padding(top = 16.dp, end = 97.dp)) }
    }
    if (state.step == WelcomeStep.SignIn) TvAccountNumberPanel(account, accountViewModel::onAction) { viewModel.onAction(WelcomeAction.Back) }
    if (account.asksAboutSwitch) TvSwitchAccountPanel(accountViewModel::onAction)
}

@Composable
private fun Start(hasInvite: Boolean, offersSignIn: Boolean, entry: FocusRequester, onAddServer: () -> Unit, onSignIn: () -> Unit) {
    if (hasInvite) SetupHeading("Set up with your phone", "Point your phone's camera at the code to add your servers there. Your phone needs to be on the same Wi-Fi as this TV.")
    else SetupHeading("Add your first server", "To set up with your phone instead, connect this TV to your home network.")
    TvButton("Add a server on this TV", onAddServer, Modifier.padding(top = 10.dp).width(ButtonWidth).entersAt(entry), ArclightIcons.Server)
    if (offersSignIn) TvButton("Enter my account number", onSignIn, Modifier.width(ButtonWidth), ArclightIcons.Key, isPrimary = false)
}

@Composable
private fun Ready(servers: List<String>, entry: FocusRequester, onFinished: () -> Unit, onAddServer: () -> Unit) {
    SetupHeading("You're ready to watch", "Connected to ${servers.joinToString(", ")}. You can add more now, or later in Settings.")
    TvButton("Start watching", onFinished, Modifier.padding(top = 10.dp).width(ButtonWidth).entersAt(entry), ArclightIcons.Play)
    TvButton("Add another server", onAddServer, Modifier.width(ButtonWidth), ArclightIcons.Server, isPrimary = false)
}

@Composable
private fun Problem(problem: WelcomeProblem, entry: FocusRequester, onAddServer: () -> Unit, onFix: () -> Unit) {
    val fix = problem.fix
    SetupHeading(problem.title, problem.message)
    fix?.let { TvButton(it, onFix, Modifier.padding(top = 10.dp).width(ButtonWidth).entersAt(entry)) }
    TvButton("Add a server on this TV", onAddServer, Modifier.width(ButtonWidth).entersAt(entry, fix == null), ArclightIcons.Server, isPrimary = fix == null)
}

@Composable
private fun SetupHeading(title: String, message: String) {
    Text(title, style = TvText.heading.copy(fontSize = 38.sp, lineHeight = 42.sp))
    Text(message, style = ArclightTheme.typography.body.copy(lineHeight = 24.sp), color = ArclightTheme.colors.muted)
}

@Composable
private fun Invite(invite: PhoneSetupInvite, modifier: Modifier) {
    Column(modifier.width(QrSize), horizontalAlignment = Alignment.CenterHorizontally) {
        TvQrCode(invite.url, QrSize)
        Text("Can't scan? Open this address on your phone and enter the code", Modifier.padding(top = 18.dp), style = TvText.detail, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center)
        Text(invite.address, Modifier.padding(top = 8.dp), style = TvText.key.copy(fontSize = 19.sp))
        Text("Code ${invite.code}", Modifier.padding(top = 4.dp), style = TvText.key, color = ArclightTheme.colors.accent)
    }
}

@Composable
fun TvTypeOnPhone(invite: PhoneSetupInvite, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        TvQrCode(invite.url, 106.dp)
        Column(Modifier.width(190.dp), Arrangement.spacedBy(4.dp)) {
            Text("Scan to type on your phone", style = TvText.overview)
            Text("Use the same Wi-Fi as this TV", style = TvText.detail, color = ArclightTheme.colors.muted)
        }
    }
}
