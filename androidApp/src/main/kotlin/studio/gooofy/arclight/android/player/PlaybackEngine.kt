package studio.gooofy.arclight.android.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.BandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.VideoPath
import kotlin.time.Duration.Companion.milliseconds

private val TIME_UPDATE_INTERVAL = 500.milliseconds

@Composable
fun rememberPlaybackEngine(plan: PlaybackPlan, stream: PlaybackStream): PlaybackEngine {
    val context = LocalContext.current
    val engine = remember(stream.endpoint.url) { PlaybackEngine(context, plan, stream) }
    DisposableEffect(engine) { onDispose(engine::close) }
    LaunchedEffect(engine) { engine.observeTime() }
    return engine
}

@Stable
class PlaybackEngine(context: Context, private val plan: PlaybackPlan, private val stream: PlaybackStream) {
    private val bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(context)
    private val diagnostics = PlaybackDiagnostics(plan, stream, bandwidthMeter)
    private var audioTrackOrdinal: Int? = null

    val player: ExoPlayer = createExoPlayer(context, plan, stream, bandwidthMeter)

    var currentTime by mutableDoubleStateOf(stream.startSeconds)
        private set
    var duration by mutableDoubleStateOf(0.0)
        private set
    var isPlaying by mutableStateOf(true)
        private set
    var isLoading by mutableStateOf(true)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var diagnosticRows by mutableStateOf(emptyList<DiagnosticRow>())
        private set

    val playbackTime: Double get() = player.currentPosition.toSeconds()

    init {
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = refresh(events)
        })
        player.addAnalyticsListener(diagnostics)
    }

    fun togglePlayback() {
        player.playWhenReady = !player.playWhenReady
    }

    fun pause() = player.pause()

    fun seek(seconds: Double) {
        val target = seconds.coerceIn(0.0, duration)
        currentTime = target
        player.seekTo((target * 1000).toLong())
    }

    fun selectAudioTrack(streamIndex: Int) {
        if (stream.isTranscoded) return
        audioTrackOrdinal = plan.audioTracks.indexOfFirst { it.streamIndex == streamIndex }.takeIf { it >= 0 }
        applyAudioSelection()
    }

    fun close() = player.release()

    suspend fun observeTime() {
        while (true) {
            currentTime = playbackTime
            diagnosticRows = diagnostics.rows(player)
            delay(TIME_UPDATE_INTERVAL)
        }
    }

    private fun refresh(events: Player.Events) {
        isPlaying = player.playWhenReady
        isLoading = player.playbackState == Player.STATE_BUFFERING
        duration = player.duration.takeIf { it != C.TIME_UNSET }?.toSeconds() ?: duration
        errorMessage = player.playerError?.let { "${it.errorCodeName}: ${it.message}" }
        if (events.contains(Player.EVENT_TRACKS_CHANGED)) applyAudioSelection()
    }

    private fun applyAudioSelection() {
        val group = audioTrackOrdinal?.let(audioGroups()::getOrNull) ?: return
        if (group.isSelected) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
    }

    private fun audioGroups(): List<Tracks.Group> = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
}

private fun createExoPlayer(context: Context, plan: PlaybackPlan, stream: PlaybackStream, bandwidthMeter: BandwidthMeter): ExoPlayer {
    val renderers = DefaultRenderersFactory(context)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        .setMediaCodecSelector(DolbyVisionCodecSelector(decodesDolbyVision = plan.videoPath == VideoPath.DolbyVisionPassthrough))
        .setEnableDecoderFallback(true)
    val dataSource = DefaultHttpDataSource.Factory().setDefaultRequestProperties(stream.endpoint.headers)
    return ExoPlayer.Builder(context, renderers)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
        .setBandwidthMeter(bandwidthMeter)
        .setAudioAttributes(movieAudioAttributes, true)
        .build()
        .apply {
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
            setMediaItem(mediaItem(stream), (stream.startSeconds * 1000).toLong())
            prepare()
            playWhenReady = true
        }
}

private val movieAudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

private fun mediaItem(stream: PlaybackStream): MediaItem = MediaItem.Builder()
    .setUri(stream.endpoint.url)
    .setMimeType(if (stream.isTranscoded) MimeTypes.APPLICATION_M3U8 else null)
    .build()

private fun Long.toSeconds(): Double = this / 1000.0
