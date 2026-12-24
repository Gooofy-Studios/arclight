package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.allCopies
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.TitleCopyFinder
import studio.gooofy.arclight.core.player.TrackChoiceProvider
import studio.gooofy.arclight.core.player.VersionOption

internal class PlannerTrackChoices(
    private val planner: PlaybackPlanner,
    private val preferences: PlaybackPreferences,
    private val copies: TitleCopyFinder,
) : TrackChoiceProvider {
    override fun choices(item: MediaItem, capabilities: DeviceCapabilities, version: VersionOption?) =
        planner.choices(item, capabilities, preferences.audioLanguage.value.effective, pick(item, version), preferences.subtitleRules(item))

    override fun remember(item: MediaItem, version: VersionOption?) {
        preferences.setRememberedVersion(item.titleKey, version?.let(VersionKey::of))
    }

    override fun rememberSubtitle(item: MediaItem, version: VersionOption, streamIndex: Int?) {
        val copy = item.allCopies.firstOrNull { version.isOn(it) } ?: return
        copy.versions.firstOrNull { it.id == version.id }?.let { preferences.rememberSubtitle(item, it, streamIndex) }
    }

    private fun pick(item: MediaItem, version: VersionOption?): VersionPick {
        val remembered = preferences.rememberedVersion(item.titleKey)
        val key = version?.let(VersionKey::of) ?: remembered
        return VersionPick(key, prefersBestCopy = copies.picksBestVersion, isRemembered = key != null && key == remembered)
    }
}
