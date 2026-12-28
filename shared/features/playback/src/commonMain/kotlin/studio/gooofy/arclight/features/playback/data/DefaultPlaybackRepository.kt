package studio.gooofy.arclight.features.playback.data

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.player.PickedArtwork
import studio.gooofy.arclight.core.storage.ServerNetwork
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository
import studio.gooofy.arclight.features.playback.domain.Trickplay

internal class DefaultPlaybackRepository(
    private val sources: SourceAccess,
    private val serverNetwork: ServerNetwork,
    private val pickedArtwork: PickedArtwork = PickedArtwork.None,
) : PlaybackRepository {
    override suspend fun item(sourceId: SourceId, itemId: ItemId) =
        withPicked(sources.withSource(sourceId) { item(it, itemId) })

    override suspend fun nextEpisode(sourceId: SourceId, episode: MediaItem) =
        sources.withSource(sourceId) { nextEpisode(it, episode) }?.let { withPicked(it) }

    override suspend fun previousEpisode(sourceId: SourceId, episode: MediaItem) =
        sources.withSource(sourceId) { previousEpisode(it, episode) }?.let { withPicked(it) }

    override suspend fun playlistItems(sourceId: SourceId, playlistId: ItemId) =
        sources.withSource(sourceId) { playlistItems(it, playlistId) }.map { withPicked(it) }

    override suspend fun streamEndpoint(sourceId: SourceId, item: MediaItem, version: MediaVersion) =
        sources.withSource(sourceId) { streamEndpoint(it, item, version) }

    override suspend fun transcodeEndpoint(sourceId: SourceId, item: MediaItem, version: MediaVersion, request: TranscodeRequest) =
        sources.withSource(sourceId) { transcodeEndpoint(it, item, version, request) }

    override suspend fun stopTranscode(sourceId: SourceId, playSessionId: String) =
        sources.withSource(sourceId) { stopTranscode(it, playSessionId) }

    override suspend fun subtitleEndpoints(sourceId: SourceId, item: MediaItem, version: MediaVersion) =
        sources.withSource(sourceId) { session ->
            version.textSubtitles.associate { it.index to subtitleEndpoint(session, item, version, it) }
        }

    override suspend fun subtitles(sourceId: SourceId, endpoint: StreamEndpoint) =
        sources.withSource(sourceId) { subtitles(it, endpoint) }

    override suspend fun trickplay(sourceId: SourceId, item: MediaItem, version: MediaVersion) =
        sources.withSource(sourceId) { trickplayImages(it, item, version)?.let(Trickplay::parse) }

    override suspend fun reportPlayback(sourceId: SourceId, report: PlaybackReport) =
        sources.withSource(sourceId) { reportPlayback(it, report) }

    override suspend fun isOnServerNetwork(sourceId: SourceId) =
        sources.withSource(sourceId) { serverNetwork.isOnServerNetwork(this, it) }

    override suspend fun setPlayed(sourceId: SourceId, itemId: ItemId, played: Boolean) =
        sources.withSource(sourceId) { setPlayed(it, itemId, played) }

    private suspend fun withPicked(item: MediaItem): MediaItem = pickedArtwork.applyTo(listOf(item)).single()
}
