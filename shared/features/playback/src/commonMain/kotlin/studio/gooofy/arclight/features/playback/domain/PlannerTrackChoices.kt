package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.TrackChoiceProvider

internal class PlannerTrackChoices(
    private val planner: PlaybackPlanner,
    private val preferences: PlaybackPreferences,
) : TrackChoiceProvider {
    override fun choices(item: MediaItem, capabilities: DeviceCapabilities, versionId: VersionId?) =
        planner.choices(item, capabilities, preferences.audioLanguage.value.effective, versionId)
}
