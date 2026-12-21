package studio.gooofy.arclight.features.settings.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.domain.AppearanceRepository
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings
import studio.gooofy.arclight.features.settings.domain.ThemeName

sealed interface AppearanceAction {
    data class SelectTheme(val theme: ThemeName) : AppearanceAction
    data class SelectAppearance(val appearance: Appearance) : AppearanceAction
    data class ShowMediaBadges(val shows: Boolean) : AppearanceAction
    data class BlurBackdrops(val blurs: Boolean) : AppearanceAction
    data class ShowSplash(val shows: Boolean) : AppearanceAction
    data class PlaySplashSound(val plays: Boolean) : AppearanceAction
    data class ShowCarousel(val shows: Boolean) : AppearanceAction
    data class TintHome(val tints: Boolean) : AppearanceAction
    data class GlitchTabSwitch(val glitches: Boolean) : AppearanceAction
    data class GlitchRows(val glitches: Boolean) : AppearanceAction
    data class GlitchTitles(val glitches: Boolean) : AppearanceAction
    data class ZoomIntoTitles(val zooms: Boolean) : AppearanceAction
}

class AppearanceViewModel(private val repository: AppearanceRepository) : ViewModel() {
    val state: StateFlow<AppearanceSettings> = repository.settings

    fun onAction(action: AppearanceAction) {
        when (action) {
            is AppearanceAction.SelectTheme -> repository.setTheme(action.theme)
            is AppearanceAction.SelectAppearance -> repository.setAppearance(action.appearance)
            is AppearanceAction.ShowMediaBadges -> repository.setShowsMediaBadges(action.shows)
            is AppearanceAction.BlurBackdrops -> repository.setBlursBackdrops(action.blurs)
            is AppearanceAction.ShowSplash -> repository.setShowsSplash(action.shows)
            is AppearanceAction.PlaySplashSound -> repository.setPlaysSplashSound(action.plays)
            is AppearanceAction.ShowCarousel -> repository.setShowsCarousel(action.shows)
            is AppearanceAction.TintHome -> repository.setTintsHome(action.tints)
            is AppearanceAction.GlitchTabSwitch -> repository.setGlitchesTabSwitch(action.glitches)
            is AppearanceAction.GlitchRows -> repository.setGlitchesRows(action.glitches)
            is AppearanceAction.GlitchTitles -> repository.setGlitchesTitles(action.glitches)
            is AppearanceAction.ZoomIntoTitles -> repository.setZoomsIntoTitles(action.zooms)
        }
    }
}
