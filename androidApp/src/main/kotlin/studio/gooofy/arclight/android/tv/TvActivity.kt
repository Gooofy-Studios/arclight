package studio.gooofy.arclight.android.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.android.ext.android.get
import org.koin.compose.viewmodel.koinViewModel
import studio.gooofy.arclight.android.arclightTypography
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.umbrella.AppResume
import studio.gooofy.arclight.ui.theme.ArclightTheme

class TvActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val appearance: AppearanceViewModel = koinViewModel()
            val settings by appearance.state.collectAsStateWithLifecycle()
            val typography = remember { arclightTypography(assets) }
            // shortcut: always dark, follow the setting once the light TV designs exist
            ArclightTheme(settings.copy(appearance = Appearance.Dark), typography) {
                TvNavHost(settings)
            }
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
}
