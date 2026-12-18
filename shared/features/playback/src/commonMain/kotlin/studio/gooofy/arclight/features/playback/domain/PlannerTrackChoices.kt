package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem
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
        planner.choices(item, capabilities, preferences.audioLanguage.value.effective, pick(item, version))

    override fun remember(item: MediaItem, version: VersionOption?) {
        preferences.setRememberedVersion(item.titleKey, version?.let(VersionKey::of))
    }

    private fun pick(item: MediaItem, version: VersionOption?): VersionPick {
        val remembered = preferences.rememberedVersion(item.titleKey)
        val key = version?.let(VersionKey::of) ?: remembered
        return VersionPick(key, prefersBestCopy = copies.picksBestVersion, isRemembered = key != null && key == remembered)
    }

    private val MediaItem.titleKey: String
        get() = TITLE_PROVIDERS.firstNotNullOfOrNull { provider -> providerIds[provider]?.let { "${type.name}:$provider.$it" } }
            ?: "${sourceId.value}/${id.value}"

    private companion object {
        val TITLE_PROVIDERS = listOf("imdb", "tmdb", "tvdb")
    }
}
