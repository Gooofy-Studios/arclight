package studio.gooofy.arclight.features.playback.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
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

    fun report(sourceId: SourceId, report: PlaybackReport) {
        pending.trySend { repository.reportPlayback(sourceId, report) }
    }

    fun markPlayed(sourceId: SourceId, itemId: ItemId) {
        pending.trySend { repository.setPlayed(sourceId, itemId, played = true) }
    }

    private suspend fun send(call: suspend () -> Unit) {
        try {
            call()
        } catch (_: AppException) {
        }
    }
}
