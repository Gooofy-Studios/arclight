package studio.gooofy.arclight.android.player

import android.content.Context
import android.os.Looper
import androidx.media3.common.Format
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.text.TextOutput
import studio.gooofy.arclight.features.playback.domain.SyncOffsets

class SyncClock {
    @Volatile var audioUs = 0L
        private set

    @Volatile var subtitleUs = 0L
        private set

    fun apply(sync: SyncOffsets) {
        audioUs = sync.audioSeconds.toMicros()
        subtitleUs = sync.subtitleSeconds.toMicros()
    }
}

class SyncedRenderersFactory(context: Context, private val clock: SyncClock, private val soundGate: SoundGate) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParameters: Boolean): AudioSink? =
        super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParameters)?.let { ArclightAudioSink(it, clock, soundGate) }

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        val renderers = ArrayList<Renderer>()
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, renderers)
        renderers.mapTo(out) { DelayedTextRenderer(it, clock) }
    }
}

private class ArclightAudioSink(sink: AudioSink, private val clock: SyncClock, private val soundGate: SoundGate) : ForwardingAudioSink(sink) {
    override fun supportsFormat(format: Format): Boolean = soundGate.allows(format) && super.supportsFormat(format)

    override fun getFormatSupport(format: Format): Int = if (soundGate.allows(format)) super.getFormatSupport(format) else AudioSink.SINK_FORMAT_UNSUPPORTED

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val position = super.getCurrentPositionUs(sourceEnded)
        return if (position == AudioSink.CURRENT_POSITION_NOT_SET) position else position + clock.audioUs
    }
}

private class DelayedTextRenderer(renderer: Renderer, private val clock: SyncClock) : ForwardingRenderer(renderer) {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) = super.render(positionUs - clock.subtitleUs, elapsedRealtimeUs)
}

private fun Double.toMicros(): Long = (this * 1_000_000).toLong()
