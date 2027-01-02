package studio.gooofy.arclight.android.tv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.android.ext.android.get
import org.koin.compose.viewmodel.koinViewModel
import studio.gooofy.arclight.android.SplashOverlay
import studio.gooofy.arclight.android.arclightTypography
import studio.gooofy.arclight.android.tv.settings.onTv
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.components.SplashHandoff
import studio.gooofy.arclight.ui.theme.ArclightTheme
import studio.gooofy.arclight.umbrella.AppResume

private val splashSkipKeys = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK)

class TvActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val appearance: AppearanceViewModel = koinViewModel()
            val settings by appearance.state.collectAsStateWithLifecycle()
            val typography = remember { arclightTypography(assets) }
            ArclightTheme(settings.copy(appearance = settings.appearance.onTv), typography) {
                Box {
                    TvNavHost(appearance, settings)
                    SplashOverlay(animates = settings.showsSplash)
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!SplashHandoff.isShowing) return super.dispatchKeyEvent(event)
        if (event.keyCode in splashSkipKeys) SplashHandoff.skip()
        return true
    }

    override fun onStart() {
        super.onStart()
        get<AppResume>().resumed()
    }

    override fun onStop() {
        get<AppResume>().paused()
        super.onStop()
    }
}
