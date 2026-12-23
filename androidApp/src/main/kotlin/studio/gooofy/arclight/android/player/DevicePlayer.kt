package studio.gooofy.arclight.android.player

import android.os.Looper
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import studio.gooofy.arclight.features.playback.presentation.DeviceControl
import studio.gooofy.arclight.features.playback.presentation.DevicePlayback
import kotlin.math.roundToInt

class DevicePlayer(private val onControl: (DeviceControl) -> Unit) : SimpleBasePlayer(Looper.getMainLooper()) {
    private var playback = DevicePlayback(positionSeconds = 0.0, durationSeconds = 0.0, isPlaying = false)
    private var item = MediaItem.EMPTY

    fun update(playback: DevicePlayback) {
        this.playback = playback
        invalidateState()
    }

    override fun getState(): State = State.Builder()
        .setAvailableCommands(if (playback.volume == null) DEVICE_COMMANDS else VOLUME_COMMANDS)
        .setDeviceInfo(REMOTE_DEVICE)
        .setDeviceVolume(volumeStep)
        .setPlaylist(listOf(MediaItemData.Builder(DEVICE_ITEM).setMediaItem(item).setDurationUs(playback.durationSeconds.toMicros()).build()))
        .setPlaybackState(Player.STATE_READY)
        .setPlayWhenReady(playback.isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        .setContentPositionMs(PositionSupplier.getExtrapolating(playback.positionSeconds.toMillis(), if (playback.isPlaying) 1f else 0f))
        .build()

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        onControl(if (playWhenReady) DeviceControl.Play else DeviceControl.Pause)
        playback = playback.copy(positionSeconds = currentPosition / 1000.0, isPlaying = playWhenReady)
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        onControl(DeviceControl.Seek(positionMs / 1000.0))
        playback = playback.copy(positionSeconds = positionMs / 1000.0)
        return Futures.immediateVoidFuture()
    }

    override fun handleSetDeviceVolume(deviceVolume: Int, flags: Int): ListenableFuture<*> {
        val level = deviceVolume.coerceIn(0, VOLUME_STEPS) / VOLUME_STEPS.toDouble()
        onControl(DeviceControl.SetVolume(level))
        playback = playback.copy(positionSeconds = currentPosition / 1000.0, volume = level)
        return Futures.immediateVoidFuture()
    }

    override fun handleIncreaseDeviceVolume(flags: Int): ListenableFuture<*> = handleSetDeviceVolume(volumeStep + 1, flags)

    override fun handleDecreaseDeviceVolume(flags: Int): ListenableFuture<*> = handleSetDeviceVolume(volumeStep - 1, flags)

    override fun handleSetMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long): ListenableFuture<*> {
        item = mediaItems.firstOrNull() ?: MediaItem.EMPTY
        return Futures.immediateVoidFuture()
    }

    override fun handlePrepare(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleStop(): ListenableFuture<*> = Futures.immediateVoidFuture()

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private val volumeStep: Int get() = ((playback.volume ?: 0.0) * VOLUME_STEPS).roundToInt()

    private companion object {
        const val VOLUME_STEPS = 15
        const val DEVICE_ITEM = "device"

        val DEVICE_COMMANDS: Player.Commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_SEEK_FORWARD,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_SET_MEDIA_ITEM,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP,
                Player.COMMAND_RELEASE,
            )
            .build()

        val VOLUME_COMMANDS: Player.Commands = DEVICE_COMMANDS.buildUpon()
            .addAll(
                Player.COMMAND_GET_DEVICE_VOLUME,
                Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS,
                Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS,
            )
            .build()

        val REMOTE_DEVICE: DeviceInfo = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE).setMaxVolume(VOLUME_STEPS).build()
    }
}

private fun Double.toMillis(): Long = (this * 1000).toLong()

private fun Double.toMicros(): Long = (this * 1_000_000).toLong()
