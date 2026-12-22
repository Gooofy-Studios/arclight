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
import studio.gooofy.arclight.core.player.LibraryChanges

class PlaybackReporter(
    private val repository: PlaybackRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val libraryChanges: LibraryChanges = LibraryChanges(),
) {
    private val pending = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (call in pending) run(call)
        }
    }

    fun report(sourceId: SourceId, report: PlaybackReport, copies: List<MediaItem> = emptyList()) {
        send(sourceId, report)
        if (report.event != PlaybackEvent.Stopped) return
        copies.forEach { copy -> send(copy.sourceId, report.forCopy(copy)) }
    }

    fun markPlayed(sourceId: SourceId, itemId: ItemId, copies: List<MediaItem> = emptyList()) {
        sendPlayed(sourceId, itemId)
        copies.forEach { copy -> sendPlayed(copy.sourceId, copy.id) }
    }

    private fun send(sourceId: SourceId, report: PlaybackReport) {
        pending.trySend {
            repository.reportPlayback(sourceId, report)
            if (report.event == PlaybackEvent.Stopped) libraryChanges.changed(report.itemId)
        }
    }

    private fun sendPlayed(sourceId: SourceId, itemId: ItemId) {
        pending.trySend {
            repository.setPlayed(sourceId, itemId, played = true)
            libraryChanges.changed(itemId)
        }
    }

    private fun PlaybackReport.forCopy(copy: MediaItem) = copy(
        itemId = copy.id,
        versionId = copy.versions.firstOrNull()?.id ?: VersionId(copy.id.value),
        isTranscoded = false,
    )

    private suspend fun run(call: suspend () -> Unit) {
        try {
            call()
        } catch (_: AppException) {
        }
    }
}
