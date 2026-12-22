package studio.gooofy.arclight.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import studio.gooofy.arclight.features.trakt.presentation.TraktAction
import studio.gooofy.arclight.features.trakt.presentation.TraktEffect
import studio.gooofy.arclight.features.trakt.presentation.TraktViewModel
import studio.gooofy.arclight.ui.TraktScreen

@Composable
internal fun TraktDestination(isPro: Boolean, onOpenPaywall: () -> Unit, onBack: () -> Unit, contentPadding: PaddingValues) {
    val viewModel: TraktViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TraktEffect.OpenSignIn -> if (!context.openSignIn(effect.url)) viewModel.onAction(TraktAction.SignInFailed)
            }
        }
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(TraktAction.SignInCancelled)
        onPauseOrDispose {}
    }
    TraktScreen(
        state,
        isPro,
        onConnect = { if (isPro) viewModel.onAction(TraktAction.Connect) else onOpenPaywall() },
        onDisconnect = { viewModel.onAction(TraktAction.Disconnect) },
        onBack = onBack,
        contentPadding = contentPadding,
    )
}

private fun Context.openSignIn(url: String): Boolean = try {
    CustomTabsIntent.Builder().build().launchUrl(this, Uri.parse(url))
    true
} catch (_: ActivityNotFoundException) {
    false
}
