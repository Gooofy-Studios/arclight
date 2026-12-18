package studio.gooofy.arclight.features.playback.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.PlaybackEvent
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId

class PlaybackReporter(
    private val repository: PlaybackRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val pending = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (call in pending) send(call)
        }
    }

    fun report(sourceId: SourceId, report: PlaybackReport, copies: List<MediaItem> = emptyList()) {
        pending.trySend { repository.reportPlayback(sourceId, report) }
        if (report.event != PlaybackEvent.Stopped) return
        copies.forEach { copy -> pending.trySend { repository.reportPlayback(copy.sourceId, report.forCopy(copy)) } }
    }

    fun markPlayed(sourceId: SourceId, itemId: ItemId, copies: List<MediaItem> = emptyList()) {
        pending.trySend { repository.setPlayed(sourceId, itemId, played = true) }
        copies.forEach { copy -> pending.trySend { repository.setPlayed(copy.sourceId, copy.id, played = true) } }
    }

    private fun PlaybackReport.forCopy(copy: MediaItem) = copy(
        itemId = copy.id,
        versionId = copy.versions.firstOrNull()?.id ?: VersionId(copy.id.value),
        isTranscoded = false,
    )

    private suspend fun send(call: suspend () -> Unit) {
        try {
            call()
        } catch (_: AppException) {
        }
    }
}
