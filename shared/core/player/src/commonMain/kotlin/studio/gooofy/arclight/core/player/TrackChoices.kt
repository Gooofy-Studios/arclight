package studio.gooofy.arclight.core.player

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId

data class TrackSelection(
    val versionId: VersionId,
    val audioStreamIndex: Int?,
    val subtitleStreamIndex: Int?,
    val sourceId: SourceId? = null,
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
    val isChosen: Boolean = false,
    val isRemembered: Boolean = false,
) {
    val selectedVersion: VersionOption? get() = versions.firstOrNull { it.id == selection.versionId && (selection.sourceId == null || it.sourceId == selection.sourceId) }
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
    val keepsCopy: Boolean = false,
)

interface TrackChoiceProvider {
    fun choices(item: MediaItem, capabilities: DeviceCapabilities, version: VersionOption? = null): TrackChoices?

    fun remember(item: MediaItem, version: VersionOption?)

    fun rememberSubtitle(item: MediaItem, version: VersionOption, streamIndex: Int?)
}
