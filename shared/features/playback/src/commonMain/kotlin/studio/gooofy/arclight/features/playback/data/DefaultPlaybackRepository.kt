package studio.gooofy.arclight.features.playback.data

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository

internal class DefaultPlaybackRepository(private val sources: SourceAccess) : PlaybackRepository {
    override suspend fun item(sourceId: SourceId, itemId: ItemId) =
        sources.withSource(sourceId) { item(it, itemId) }

    override suspend fun streamEndpoint(sourceId: SourceId, item: MediaItem, version: MediaVersion) =
        sources.withSource(sourceId) { streamEndpoint(it, item, version) }

    override suspend fun subtitleEndpoints(sourceId: SourceId, item: MediaItem, version: MediaVersion) =
        sources.withSource(sourceId) { session ->
            version.textSubtitles.associate { it.index to subtitleEndpoint(session, item, version, it) }
        }

    override suspend fun subtitles(sourceId: SourceId, endpoint: StreamEndpoint) =
        sources.withSource(sourceId) { subtitles(it, endpoint) }

    override suspend fun reportPlayback(sourceId: SourceId, report: PlaybackReport) =
        sources.withSource(sourceId) { reportPlayback(it, report) }
}
