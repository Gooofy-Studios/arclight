package studio.gooofy.arclight.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.profiles.presentation.PinAction
import studio.gooofy.arclight.features.profiles.presentation.PinResetCopy
import studio.gooofy.arclight.features.profiles.presentation.PinState
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.features.profiles.presentation.PinViewModel
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.PinPad
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun PinScreen(viewModel: PinViewModel, onUnlocked: () -> Unit, onBack: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.effects.collect { onUnlocked() } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).padding(horizontal = ArclightSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.l),
    ) {
        CircleButton(
            ArclightIcons.ArrowBack,
            "Back",
            if (state.isResetting) ({ viewModel.onAction(PinAction.CancelReset) }) else onBack,
            Modifier.align(Alignment.Start),
        )
        ProfileFace(state.profile.initial, state.profile.avatar)
        val resetUser = state.resetUser.takeIf { state.isResetting }
        if (resetUser == null) PinEntry(state, viewModel::onAction) else PasswordReset(state, resetUser, viewModel::onAction)
    }
}

@Composable
private fun PinEntry(state: PinState, onAction: (PinAction) -> Unit) {
    val colors = ArclightTheme.colors
    Text("Enter ${state.profile.name}'s PIN", style = ArclightTheme.typography.title, textAlign = TextAlign.Center)
    PinPad(state.digits, onDigit = { onAction(PinAction.Digit(it)) }, onDelete = { onAction(PinAction.Delete) })
    Text(if (state.isWrong) "Wrong PIN. Try again." else " ", style = ArclightTheme.typography.secondary, color = colors.accent)
    if (state.canReset) {
        Text(
            "Forgot PIN?",
            Modifier.clickable { onAction(PinAction.Forgot) }.padding(ArclightSpace.xs),
            style = ArclightTheme.typography.bodyStrong,
            color = colors.accent,
        )
    }
}

@Composable
private fun PasswordReset(state: PinState, user: ServerUser, onAction: (PinAction) -> Unit) {
    val colors = ArclightTheme.colors
    Column(Modifier.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        Text("Forgot PIN", Modifier.fillMaxWidth(), style = ArclightTheme.typography.title, textAlign = TextAlign.Center)
        Text(
            PinResetCopy.message(state.profile.name, user),
            style = ArclightTheme.typography.body,
            color = colors.muted,
        )
        ArclightTextField(
            state.password,
            { onAction(PinAction.PasswordChanged(it)) },
            label = PinResetCopy.label(user),
            keyboardOptions = KeyboardOptions(keyboardType = if (user.usesPin) KeyboardType.NumberPassword else KeyboardType.Password),
            isSecret = true,
        )
        if (state.isPasswordWrong) {
            Text(PinResetCopy.wrong(user), style = ArclightTheme.typography.secondary, color = colors.accent)
        }
        ArclightButton(
            "Turn off PIN",
            { onAction(PinAction.SubmitPassword) },
            Modifier.fillMaxWidth(),
            enabled = state.password.isNotEmpty(),
            isLoading = state.isChecking,
        )
    }
}
