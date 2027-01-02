package studio.gooofy.arclight.android.player

import android.content.Context
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioCapabilities

private val audioOutputErrors = setOf(PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED, PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED)

internal fun soundOutput(context: Context): AudioCapabilities = AudioCapabilities.getCapabilities(context, movieAudioAttributes, null, emptyList())

class SoundGate {
    @Volatile var allowsEncoded = true

    fun allows(format: Format): Boolean = allowsEncoded || format.sampleMimeType == MimeTypes.AUDIO_RAW
}

class OriginalSound(private val context: Context, private val player: ExoPlayer, private val gate: SoundGate) {
    private var isEnabled = true
    private var isNormalSpeed = true
    private var hasFailed = false

    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
        update()
    }

    fun setSpeed(speed: Double) {
        isNormalSpeed = speed == 1.0
        update()
    }

    fun recover(error: PlaybackException) {
        if (!gate.allowsEncoded || error.errorCode !in audioOutputErrors) return
        hasFailed = true
        gate.allowsEncoded = false
        player.prepare()
    }

    private fun update() {
        val allowsEncoded = isEnabled && isNormalSpeed && !hasFailed
        if (gate.allowsEncoded == allowsEncoded) return
        gate.allowsEncoded = allowsEncoded
        if (player.audioFormat?.let(::canPassThrough) == true) restart()
    }

    private fun canPassThrough(format: Format): Boolean =
        soundOutput(context).isPassthroughPlaybackSupported(format, movieAudioAttributes)

    private fun restart() {
        player.stop()
        player.prepare()
    }
}
