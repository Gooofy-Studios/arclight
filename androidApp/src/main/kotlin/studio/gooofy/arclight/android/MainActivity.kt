package studio.gooofy.arclight.android

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.android.ext.android.get
import org.koin.compose.viewmodel.koinViewModel
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.features.trakt.domain.TraktSignIn
import studio.gooofy.arclight.ui.theme.ArclightTheme
import studio.gooofy.arclight.umbrella.AppResume

class MainActivity : ComponentActivity() {
    private val keyboard = KeyboardInput()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lockPhonesToPortrait()
        if (savedInstanceState == null) finishTraktSignIn(intent)
        enableEdgeToEdge()
        setContent {
            val appearance: AppearanceViewModel = koinViewModel()
            val settings by appearance.state.collectAsStateWithLifecycle()
            val typography = remember { arclightTypography(assets) }
            ArclightTheme(settings, typography) {
                SystemBarsFollowTheme(ArclightTheme.isDark)
                CompositionLocalProvider(LocalKeyboardInput provides keyboard) {
                    Box {
                        ArclightNavHost(appearance)
                        SplashOverlay(animates = settings.showsSplash)
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = keyboard.dispatch(event) || super.dispatchKeyEvent(event)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        finishTraktSignIn(intent)
    }

    private fun finishTraktSignIn(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) intent.dataString?.let { get<TraktSignIn>().finish(it) }
    }

    private fun lockPhonesToPortrait() {
        if (resources.configuration.isPhone) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    override fun onStart() {
        super.onStart()
        get<AppResume>().resumed()
    }

    override fun onStop() {
        get<AppResume>().paused()
        super.onStop()
    }

    @Composable
    private fun SystemBarsFollowTheme(isDark: Boolean) {
        DisposableEffect(isDark) {
            val style = if (isDark) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            }
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose {}
        }
    }
}

private const val TABLET_MIN_WIDTH_DP = 600

internal val Configuration.isPhone: Boolean get() = smallestScreenWidthDp < TABLET_MIN_WIDTH_DP && !isTv

private val Configuration.isTv: Boolean get() = uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
