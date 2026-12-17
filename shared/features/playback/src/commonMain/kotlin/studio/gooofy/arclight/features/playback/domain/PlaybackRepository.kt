package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.TranscodeRequest

interface PlaybackRepository {
    suspend fun item(sourceId: SourceId, itemId: ItemId): MediaItem
    suspend fun nextEpisode(sourceId: SourceId, episode: MediaItem): MediaItem?
    suspend fun previousEpisode(sourceId: SourceId, episode: MediaItem): MediaItem?
    suspend fun playlistItems(sourceId: SourceId, playlistId: ItemId): List<MediaItem>
    suspend fun streamEndpoint(sourceId: SourceId, item: MediaItem, version: MediaVersion): StreamEndpoint
    suspend fun transcodeEndpoint(sourceId: SourceId, item: MediaItem, version: MediaVersion, request: TranscodeRequest): StreamEndpoint
    suspend fun stopTranscode(sourceId: SourceId, playSessionId: String)
    suspend fun subtitleEndpoints(sourceId: SourceId, item: MediaItem, version: MediaVersion): Map<Int, StreamEndpoint>
    suspend fun subtitles(sourceId: SourceId, endpoint: StreamEndpoint): String
    suspend fun trickplay(sourceId: SourceId, item: MediaItem, version: MediaVersion): Trickplay?
    suspend fun reportPlayback(sourceId: SourceId, report: PlaybackReport)
    suspend fun setPlayed(sourceId: SourceId, itemId: ItemId, played: Boolean)
    suspend fun isOnServerNetwork(sourceId: SourceId): Boolean?
}
