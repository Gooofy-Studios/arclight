package studio.gooofy.arclight.core.player

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.VersionId

data class TrackSelection(
    val versionId: VersionId,
    val audioStreamIndex: Int?,
    val subtitleStreamIndex: Int?,
)

data class SubtitleOption(
    val streamIndex: Int,
    val label: String,
)

data class TrackChoices(
    val versions: List<VersionOption>,
    val audioTracks: List<AudioTrack>,
    val subtitles: List<SubtitleOption>,
    val selection: TrackSelection,
) {
    val selectedVersion: VersionOption? get() = versions.firstOrNull { it.id == selection.versionId }
    val selectedAudio: AudioTrack? get() = audioTracks.firstOrNull { it.streamIndex == selection.audioStreamIndex }
    val selectedSubtitle: SubtitleOption? get() = subtitles.firstOrNull { it.streamIndex == selection.subtitleStreamIndex }
}

data class PlaybackStart(
    val selection: TrackSelection? = null,
    val fromBeginning: Boolean = false,
    val isExtra: Boolean = false,
    val playlistId: ItemId? = null,
    val positionSeconds: Double? = null,
    val isCast: Boolean = false,
    val savesHistory: Boolean = true,
)

interface TrackChoiceProvider {
    fun choices(item: MediaItem, capabilities: DeviceCapabilities, versionId: VersionId? = null): TrackChoices?
}
