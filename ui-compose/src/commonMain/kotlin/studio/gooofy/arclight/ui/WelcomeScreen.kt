package studio.gooofy.arclight.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.account.presentation.AccountAction
import studio.gooofy.arclight.features.account.presentation.AccountState
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.account.presentation.WelcomeAction
import studio.gooofy.arclight.features.account.presentation.WelcomeCopy
import studio.gooofy.arclight.features.account.presentation.WelcomeProblem
import studio.gooofy.arclight.features.account.presentation.WelcomeStep
import studio.gooofy.arclight.features.account.presentation.WelcomeViewModel
import studio.gooofy.arclight.features.account.presentation.fix
import studio.gooofy.arclight.features.account.presentation.message
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.library.presentation.HomeCopy
import studio.gooofy.arclight.ui.components.AppTile
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.DenBackground
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.PUSH_PARALLAX
import studio.gooofy.arclight.ui.components.PushSpec
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val WelcomeMaxWidth = 420.dp

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun WelcomeScreen(
    viewModel: WelcomeViewModel,
    accountViewModel: AccountViewModel,
    isPro: Boolean,
    onAddServer: () -> Unit,
    onOpenPaywall: () -> Unit,
    onFinished: () -> Unit,
    onExit: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account by accountViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.hasServers) { if (state.hasServers) onFinished() }
    BackHandler { if (state.step == WelcomeStep.SignIn) viewModel.onAction(WelcomeAction.Back) else onExit() }
    AnimatedContent(state, transitionSpec = { betweenSteps(initialState.step, targetState.step) }, contentKey = { it.step }, label = "welcome") { shown ->
        DenBackground {
            when (shown.step) {
                WelcomeStep.Start -> WelcomeStart(shown.offersSignIn, onAddServer, { viewModel.onAction(WelcomeAction.EnterNumber) }, contentPadding)
                WelcomeStep.SignIn -> WelcomeSignIn(account, accountViewModel::onAction, { viewModel.onAction(WelcomeAction.Back) }, contentPadding)
                WelcomeStep.Fetching -> FetchingServers(contentPadding)
                WelcomeStep.Stuck -> shown.problem?.let { problem ->
                    val fix = { if (problem == WelcomeProblem.NeedsPro && !isPro) onOpenPaywall() else viewModel.onAction(WelcomeAction.Retry) }
                    FetchProblem(problem, fix, onAddServer, contentPadding)
                }
            }
        }
    }
    if (account.asksAboutSwitch) SwitchAccountDialog(accountViewModel::onAction)
}

private fun betweenSteps(from: WelcomeStep, to: WelcomeStep): ContentTransform = when {
    to == WelcomeStep.SignIn -> slideInHorizontally(PushSpec) { it } togetherWith slideOutHorizontally(PushSpec) { -(it * PUSH_PARALLAX).toInt() }
    from == WelcomeStep.SignIn && to == WelcomeStep.Start -> ContentTransform(
        slideInHorizontally(PushSpec) { -(it * PUSH_PARALLAX).toInt() },
        slideOutHorizontally(PushSpec) { it },
        targetContentZIndex = -1f,
    )
    else -> fadeIn() togetherWith fadeOut()
}

@Composable
private fun WelcomeStart(offersSignIn: Boolean, onAddServer: () -> Unit, onSignIn: () -> Unit, contentPadding: PaddingValues) {
    WelcomePage(
        contentPadding,
        actions = {
            ArclightButton(WelcomeCopy.ADD_SERVER, onAddServer, Modifier.fillMaxWidth())
            if (offersSignIn) SignInLink(onSignIn)
        },
    ) {
        AppTile(120.dp)
        Text(WelcomeCopy.NAME, Modifier.padding(top = 34.dp), style = ArclightTheme.typography.largeTitle.copy(fontSize = 40.sp, lineHeight = 44.sp))
        MutedText(WelcomeCopy.tagline(LocalWindowLayout.current.isTablet), Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun SignInLink(onClick: () -> Unit) {
    val accent = ArclightTheme.colors.accent
    Text(
        buildAnnotatedString {
            append(WelcomeCopy.HAS_ACCOUNT + " ")
            withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(WelcomeCopy.ENTER_NUMBER) }
        },
        Modifier.clickable(role = Role.Button, onClick = onClick).padding(ArclightSpace.s),
        style = ArclightTheme.typography.secondary,
        color = ArclightTheme.colors.muted,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun WelcomeSignIn(account: AccountState, onAction: (AccountAction) -> Unit, onBack: () -> Unit, contentPadding: PaddingValues) {
    FormColumn(contentPadding, ArclightSpace.l) {
        CircleButton(ArclightIcons.ArrowBack, "Back", onBack)
        Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            Text(WelcomeCopy.SIGN_IN_TITLE, style = ArclightTheme.typography.largeTitle)
            Text(WelcomeCopy.SIGN_IN_MESSAGE, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
        }
        AccountNumberForm(account, WelcomeCopy.NUMBER_LABEL, ButtonStyle.Primary, onAction)
        account.error?.let { AccountMessage(it.text, isError = true) }
    }
}

@Composable
private fun FetchingServers(contentPadding: PaddingValues) {
    WelcomePage(contentPadding) {
        LoadingNotice(WelcomeCopy.FETCHING_TITLE, WelcomeCopy.FETCHING_MESSAGE)
    }
}

@Composable
internal fun LibraryLoading(modifier: Modifier = Modifier) {
    LoadingNotice(HomeCopy.LOADING_TITLE, HomeCopy.LOADING_MESSAGE, modifier.fillMaxWidth().padding(horizontal = ArclightSpace.xl))
}

@Composable
internal fun LoadingNotice(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        LoadingDial()
        WelcomeHeading(title, message)
    }
}

@Composable
private fun FetchProblem(problem: WelcomeProblem, onFix: () -> Unit, onAddServer: () -> Unit, contentPadding: PaddingValues) {
    val fix = problem.fix
    WelcomePage(
        contentPadding,
        actions = {
            fix?.let { ArclightButton(it, onFix, Modifier.fillMaxWidth()) }
            ArclightButton(WelcomeCopy.ADD_SERVER, onAddServer, Modifier.fillMaxWidth(), style = if (fix == null) ButtonStyle.Primary else ButtonStyle.Secondary)
        },
    ) {
        AppTile(84.dp)
        WelcomeHeading(problem.title, problem.message)
    }
}

@Composable
private fun WelcomeHeading(title: String, message: String) {
    Text(title, Modifier.padding(top = ArclightSpace.xl), style = ArclightTheme.typography.largeTitle, textAlign = TextAlign.Center)
    MutedText(message, Modifier.padding(top = ArclightSpace.xs))
}

@Composable
private fun MutedText(text: String, modifier: Modifier) {
    Text(text, modifier, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center)
}

@Composable
private fun WelcomePage(contentPadding: PaddingValues, actions: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.TopCenter) {
        val height = maxHeight
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = WelcomeMaxWidth).fillMaxWidth().heightIn(min = height).padding(horizontal = 30.dp, vertical = ArclightSpace.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.fillMaxWidth().padding(top = height * CONTENT_TOP), horizontalAlignment = Alignment.CenterHorizontally, content = content)
                Column(
                    Modifier.fillMaxWidth().padding(top = ArclightSpace.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
                    content = actions,
                )
            }
        }
    }
}

private const val CONTENT_TOP = 0.14f
