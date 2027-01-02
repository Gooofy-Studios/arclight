package studio.gooofy.arclight.android.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.cast.presentation.CastSignInAction
import studio.gooofy.arclight.features.cast.presentation.CastSignInCopy
import studio.gooofy.arclight.features.cast.presentation.CastSignInViewModel
import studio.gooofy.arclight.features.pro.presentation.detail

@Composable
fun TvCastSignIn(viewModel: CastSignInViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val request = state.request ?: return
    val cancel = { viewModel.onAction(CastSignInAction.Cancel) }
    val message = if (state.failed) CastSignInCopy.failed(request) else CastSignInCopy.detail(request)
    key(request.id) {
        if (request.needsPassword) {
            TvTextPanel(CastSignInCopy.title(request), CastSignInCopy.secretLabel(request), CastSignInCopy.SIGN_IN, cancel, message, isSecret = true, isLoading = state.isSigningIn) {
                viewModel.onAction(CastSignInAction.SignIn(it))
            }
        } else {
            TvChoicePanel(CastSignInCopy.title(request), listOf(TvChoice(CastSignInCopy.SIGN_IN), TvChoice(CastSignInCopy.CANCEL)), cancel, message) {
                if (it == 0) viewModel.onAction(CastSignInAction.SignIn("")) else cancel()
            }
        }
    }
}
