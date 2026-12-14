package studio.gooofy.arclight.features.playback.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceId

class PlaybackReporter(
    private val repository: PlaybackRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val pending = Channel<Pair<SourceId, PlaybackReport>>(Channel.UNLIMITED)

    init {
        scope.launch {
            for ((sourceId, report) in pending) send(sourceId, report)
        }
    }

    fun report(sourceId: SourceId, report: PlaybackReport) {
        pending.trySend(sourceId to report)
    }

    private suspend fun send(sourceId: SourceId, report: PlaybackReport) {
        try {
            repository.reportPlayback(sourceId, report)
        } catch (_: AppException) {
        }
    }
}
