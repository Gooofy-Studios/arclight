package studio.gooofy.arclight.features.playback.presentation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.cast.domain.CastChannel
import studio.gooofy.arclight.features.cast.domain.CastMessage
import studio.gooofy.arclight.features.cast.domain.DeviceCasting
import studio.gooofy.arclight.features.cast.domain.NearbyDevice

internal class DeviceCastLink(
    private val scope: CoroutineScope,
    private val casting: DeviceCasting,
    private val onMessage: (CastMessage) -> Unit,
    private val onLost: () -> Unit,
) {
    private val farewells = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var channel: CastChannel? = null
    private var listening: Job? = null

    var device: NearbyDevice? = null
        private set

    fun start(device: NearbyDevice, play: CastMessage.Play) {
        stop(stopsReceiver = false)
        this.device = device
        listening = scope.launch {
            val connected = connect(device) ?: return@launch onLost()
            channel = connected
            connected.send(play)
            connected.messages.collect(onMessage)
            if (channel == connected) onLost()
        }
    }

    fun send(message: CastMessage) {
        val connected = channel ?: return
        scope.launch { connected.send(message) }
    }

    fun stop(stopsReceiver: Boolean) {
        val connected = channel
        channel = null
        device = null
        listening?.cancel()
        listening = null
        if (connected == null) return
        if (!stopsReceiver) return connected.close()
        farewells.launch {
            connected.send(CastMessage.Stop)
            connected.close()
        }
    }

    private suspend fun connect(device: NearbyDevice): CastChannel? = try {
        casting.connect(device)
    } catch (_: TimeoutCancellationException) {
        null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
