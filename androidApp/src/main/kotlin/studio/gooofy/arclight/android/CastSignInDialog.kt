package studio.gooofy.arclight.android

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import studio.gooofy.arclight.android.player.panelSurface
import studio.gooofy.arclight.features.cast.data.CastSignIn
import studio.gooofy.arclight.features.cast.presentation.CastSignInAction
import studio.gooofy.arclight.features.cast.presentation.CastSignInCopy
import studio.gooofy.arclight.features.cast.presentation.CastSignInState
import studio.gooofy.arclight.features.cast.presentation.CastSignInViewModel
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val DialogWidth = 420.dp

@Composable
fun CastSignInOverlay() {
    val viewModel: CastSignInViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val request = state.request ?: return
    key(request.id) { CastSignInDialog(request, state, viewModel::onAction) }
}

@Composable
private fun CastSignInDialog(request: CastSignIn, state: CastSignInState, onAction: (CastSignInAction) -> Unit) {
    val colors = ArclightTheme.colors
    var password by remember { mutableStateOf("") }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(interactionSource = null, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.imePadding().padding(ArclightSpace.m).widthIn(max = DialogWidth).panelSurface().padding(ArclightSpace.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            Text(CastSignInCopy.title(request), style = ArclightTheme.typography.section, color = colors.text, textAlign = TextAlign.Center)
            Text(CastSignInCopy.detail(request), style = ArclightTheme.typography.secondary, color = colors.muted, textAlign = TextAlign.Center)
            if (request.needsPassword) {
                ArclightTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = CastSignInCopy.secretLabel(request),
                    keyboardOptions = KeyboardOptions(keyboardType = if (request.usesPin) KeyboardType.NumberPassword else KeyboardType.Password),
                    isSecret = true,
                )
            }
            if (state.failed) {
                Text(CastSignInCopy.failed(request), style = ArclightTheme.typography.secondary, color = colors.danger, textAlign = TextAlign.Center)
            }
            Row(Modifier.fillMaxWidth().padding(top = ArclightSpace.xs), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ArclightButton(CastSignInCopy.CANCEL, { onAction(CastSignInAction.Cancel) }, Modifier.weight(1f), style = ButtonStyle.Secondary)
                ArclightButton(CastSignInCopy.SIGN_IN, { onAction(CastSignInAction.SignIn(password)) }, Modifier.weight(1f), isLoading = state.isSigningIn)
            }
        }
    }
}
