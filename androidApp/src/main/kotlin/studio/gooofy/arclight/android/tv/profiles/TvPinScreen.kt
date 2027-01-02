package studio.gooofy.arclight.android.tv.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.TvButton
import studio.gooofy.arclight.android.tv.TvPage
import studio.gooofy.arclight.android.tv.TvPressable
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.TvTextPanel
import studio.gooofy.arclight.android.tv.entersAt
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.features.profiles.presentation.PIN_LENGTH
import studio.gooofy.arclight.features.profiles.presentation.PinAction
import studio.gooofy.arclight.features.profiles.presentation.PinResetCopy
import studio.gooofy.arclight.features.profiles.presentation.PinViewModel
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val KeySize = 58.dp
private val KeyGap = 14.dp
private val keyRows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))
private const val EMPTY_DOT_ALPHA = 0.27f

@Composable
fun TvPinScreen(viewModel: PinViewModel, onUnlocked: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entry = rememberEntry()
    LaunchedEffect(viewModel) { viewModel.effects.collect { onUnlocked() } }
    TvPage(entry) {
        Row(Modifier.align(Alignment.Center), Arrangement.spacedBy(90.dp), Alignment.CenterVertically) {
            Column(Modifier.width(300.dp), Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
                ProfileFace(state.profile.initial, state.profile.avatar, size = 96.dp)
                Text("Enter ${state.profile.name}'s PIN", style = TvText.panel, textAlign = TextAlign.Center)
                TvPinDots(state.digits)
                Text(if (state.isWrong) "Wrong PIN. Try again." else " ", style = TvText.overview, color = ArclightTheme.colors.accent)
                if (state.canReset) TvButton("Forgot PIN?", { viewModel.onAction(PinAction.Forgot) }, isPrimary = false)
            }
            TvPinPad({ viewModel.onAction(PinAction.Digit(it)) }, { viewModel.onAction(PinAction.Delete) }, entry)
        }
    }
    state.resetUser?.takeIf { state.isResetting }?.let { user ->
        TvTextPanel(
            "Forgot PIN",
            PinResetCopy.label(user),
            "Turn off PIN",
            { viewModel.onAction(PinAction.CancelReset) },
            if (state.isPasswordWrong) PinResetCopy.wrong(user) else PinResetCopy.message(state.profile.name, user),
            isSecret = true,
            isLoading = state.isChecking,
        ) {
            viewModel.onAction(PinAction.PasswordChanged(it))
            viewModel.onAction(PinAction.SubmitPassword)
        }
    }
}

@Composable
fun TvPinDots(digits: Int, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Row(modifier.semantics { contentDescription = "$digits of $PIN_LENGTH digits" }, Arrangement.spacedBy(16.dp)) {
        repeat(PIN_LENGTH) { index ->
            val isFilled = index < digits
            Box(Modifier.size(14.dp).background(if (isFilled) colors.text else Color.Transparent, CircleShape).border(2.dp, if (isFilled) Color.Transparent else colors.text.copy(alpha = EMPTY_DOT_ALPHA), CircleShape))
        }
    }
}

@Composable
fun TvPinPad(onDigit: (Int) -> Unit, onDelete: () -> Unit, entry: FocusRequester, modifier: Modifier = Modifier) {
    Column(modifier, Arrangement.spacedBy(KeyGap)) {
        keyRows.forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) { row.forEach { PinKey(it, onDigit, Modifier.entersAt(entry, it == 5)) } } }
        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            Spacer(Modifier.size(KeySize))
            PinKey(0, onDigit, Modifier)
            TvPressable(onDelete, ArclightRadius.pill, Modifier.size(KeySize)) { isFocused ->
                Icon(ArclightIcons.Backspace, "Delete", Modifier.size(20.dp), tint = if (isFocused) ArclightTheme.colors.onAccent else ArclightTheme.colors.text)
            }
        }
    }
}

@Composable
private fun PinKey(digit: Int, onDigit: (Int) -> Unit, modifier: Modifier) {
    val colors = ArclightTheme.colors
    TvPressable({ onDigit(digit) }, ArclightRadius.pill, modifier.size(KeySize), container = colors.raised) { isFocused ->
        Text("$digit", style = TvText.key.copy(fontSize = 21.sp), color = if (isFocused) colors.onAccent else colors.text)
    }
}
