package studio.gooofy.arclight.android.player

import android.media.audiofx.LoudnessEnhancer
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import kotlin.math.log10
import kotlin.math.roundToInt

private const val MILLIBELS_PER_TENFOLD = 2000

@OptIn(UnstableApi::class)
class VolumeBooster(player: ExoPlayer) {
    private var enhancer: LoudnessEnhancer? = null
    private var gain = 1.0

    init {
        attach(player.audioSessionId)
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) = attach(audioSessionId)
        })
    }

    fun setGain(gain: Double) {
        this.gain = gain
        apply()
    }

    fun release() {
        enhancer?.release()
        enhancer = null
    }

    private fun attach(sessionId: Int) {
        release()
        enhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        apply()
    }

    private fun apply() {
        val enhancer = enhancer ?: return
        runCatching {
            enhancer.setTargetGain((MILLIBELS_PER_TENFOLD * log10(gain)).roundToInt())
            enhancer.enabled = gain > 1.0
        }
    }
}
