package studio.gooofy.arclight.features.playback.data

import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.SourceConnectors
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.features.playback.domain.PlaybackRepository

internal class DefaultPlaybackRepository(
    private val connectors: SourceConnectors,
    private val sessionStore: SessionStore,
) : PlaybackRepository {
    override suspend fun item(sourceId: SourceId, itemId: ItemId) =
        sessionStore.session(sourceId).let { connectors[it.kind].item(it, itemId) }

    override suspend fun streamEndpoint(sourceId: SourceId, item: MediaItem, version: MediaVersion) =
        sessionStore.session(sourceId).let { connectors[it.kind].streamEndpoint(it, item, version) }
}
