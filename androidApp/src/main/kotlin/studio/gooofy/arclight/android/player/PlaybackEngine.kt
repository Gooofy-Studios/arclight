package studio.gooofy.arclight.android.player

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.util.Rational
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
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.BandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.session.MediaSession
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicLong
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.features.playback.domain.BufferSize
import studio.gooofy.arclight.features.playback.domain.SyncOffsets
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.features.library.presentation.playingLabel
import studio.gooofy.arclight.features.playback.presentation.DeviceControl
import studio.gooofy.arclight.features.playback.presentation.DevicePlayback
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private val TIME_UPDATE_INTERVAL = 500.milliseconds
private val DOWNLOAD_HEAD_START = 4.seconds
private const val BUFFER_SHARE_OF_HEAP = 3
private const val BYTES_PER_MEGABYTE = 1 shl 20

enum class PlaybackOutput { Local, GoogleCast, Device }

@Composable
fun rememberPlaybackEngine(
    plan: PlaybackPlan,
    stream: PlaybackStream,
    bufferSize: BufferSize,
    output: PlaybackOutput,
    onDeviceControl: (DeviceControl) -> Unit,
): PlaybackEngine {
    val context = LocalContext.current
    val engine = remember(stream.endpoint.url, output) { PlaybackEngine(context, plan, stream, bufferSize, output, onDeviceControl) }
    DisposableEffect(engine) { onDispose(engine::close) }
    LaunchedEffect(engine) { engine.observeTime() }
    return engine
}

@Stable
class PlaybackEngine(
    context: Context,
    private val plan: PlaybackPlan,
    private val stream: PlaybackStream,
    bufferSize: BufferSize,
    private val output: PlaybackOutput,
    onDeviceControl: (DeviceControl) -> Unit,
) {
    private val isLocal = output == PlaybackOutput.Local
    private val bandwidthMeter = DefaultBandwidthMeter.getSingletonInstance(context)
    private val diagnostics = PlaybackDiagnostics(plan, stream, bandwidthMeter)
    private var audioTrackOrdinal: Int? = null
    private var imageSubtitleOrdinal: Int? = null
    private val syncClock = SyncClock()
    private val soundGate = SoundGate()
    private val transfer = TransferCounter()
    private var lastTransferredBytes = 0L
    private val network = DefaultHttpDataSource.Factory().setDefaultRequestProperties(stream.endpoint.headers).setTransferListener(transfer)
    private val download = if (!stream.isTranscoded && isLocal) PlaybackDownload(context, stream.endpoint.url, network, bufferSize.bytes) else null
    private val selectsTracks = !stream.isTranscoded && isLocal

    val player: Player = when (output) {
        PlaybackOutput.Local -> createExoPlayer(context, plan, stream, bandwidthMeter, syncClock, soundGate, download?.dataSourceFactory ?: network).apply { addAnalyticsListener(diagnostics) }
        PlaybackOutput.GoogleCast -> createCastPlayer(context, stream)
        PlaybackOutput.Device -> DevicePlayer(onDeviceControl)
    }
    private val device = player as? DevicePlayer
    private val booster = (player as? ExoPlayer)?.let(::VolumeBooster)
    private val originalSound = (player as? ExoPlayer)?.let { OriginalSound(context, it, soundGate) }
    val supportsVolumeBoost: Boolean get() = booster != null
    private val session = MediaSession.Builder(context, player).setId("${stream.endpoint.url}#$output").build()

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
    var videoAspect by mutableStateOf<Rational?>(null)
        private set
    var imageCues by mutableStateOf(emptyList<Cue>())
        private set
    var bufferedTime by mutableDoubleStateOf(stream.startSeconds)
        private set
    var downloadBytesPerSecond by mutableStateOf<Double?>(null)
        private set

    val playedFraction: Float get() = (currentTime / duration.coerceAtLeast(1.0)).toFloat()
    val playbackTime: Double get() = player.currentPosition.toSeconds()

    init {
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = refresh(events)

            override fun onPlayerError(error: PlaybackException) {
                originalSound?.recover(error)
            }

            override fun onCues(cueGroup: CueGroup) {
                imageCues = cueGroup.cues.filter { it.bitmap != null }
            }
        })
        if (device == null) player.start(plan, stream, output) else player.setMediaItem(mediaItem(plan, stream, output))
    }

    fun play() = player.play()

    fun updateDevice(playback: DevicePlayback) {
        device?.update(playback)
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
        if (!selectsTracks) return
        audioTrackOrdinal = plan.audioTracks.indexOfFirst { it.streamIndex == streamIndex }.takeIf { it >= 0 }
        applyAudioSelection()
    }

    fun selectImageSubtitle(streamIndex: Int?) {
        if (!selectsTracks) return
        imageSubtitleOrdinal = streamIndex?.let { embeddedSubtitleIndices.indexOf(it).takeIf { ordinal -> ordinal >= 0 } }
        applySubtitleSelection()
    }

    fun applySync(sync: SyncOffsets) = syncClock.apply(sync)

    fun setSpeed(speed: Double) {
        player.setPlaybackSpeed(speed.toFloat())
        originalSound?.setSpeed(speed)
    }

    fun setSendsOriginalSound(enabled: Boolean) {
        originalSound?.setEnabled(enabled)
    }

    fun setVolumeBoost(gain: Double) {
        booster?.setGain(gain)
    }

    val controlsDeviceVolume: Boolean get() = player.isCommandAvailable(Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS)

    fun stepDeviceVolume(isUp: Boolean): Float {
        val device = player.deviceInfo
        val volume = (player.deviceVolume + if (isUp) 1 else -1).coerceIn(device.minVolume, device.maxVolume)
        player.setDeviceVolume(volume, 0)
        return volume / device.maxVolume.toFloat()
    }

    fun close() {
        if (output == PlaybackOutput.GoogleCast) player.stop()
        booster?.release()
        session.release()
        player.release()
        download?.close()
    }

    suspend fun observeTime() {
        while (true) {
            if (hasPosition) currentTime = playbackTime
            resumeDownload()
            bufferedTime = maxOf(player.bufferedPosition.toSeconds(), downloadedTime())
            diagnosticRows = (player as? ExoPlayer)?.let(diagnostics::rows).orEmpty()
            updateDownloadRate()
            delay(TIME_UPDATE_INTERVAL)
        }
    }

    private val hasPosition: Boolean get() = output != PlaybackOutput.GoogleCast || player.playbackState != Player.STATE_IDLE

    private fun resumeDownload() {
        if (player.totalBufferedDuration >= DOWNLOAD_HEAD_START.inWholeMilliseconds) download?.resume()
    }

    private fun downloadedTime(): Double = (download?.downloadedFraction() ?: 0.0) * duration

    private fun updateDownloadRate() {
        val bytes = transfer.bytes
        downloadBytesPerSecond = (bytes - lastTransferredBytes) / TIME_UPDATE_INTERVAL.inWholeMilliseconds.toSeconds()
        lastTransferredBytes = bytes
    }

    private fun refresh(events: Player.Events) {
        isPlaying = player.playWhenReady
        isLoading = player.playbackState == Player.STATE_BUFFERING
        duration = player.duration.takeIf { it != C.TIME_UNSET }?.toSeconds() ?: duration
        errorMessage = player.playerError?.let { "${it.errorCodeName}: ${it.message}" }
        videoAspect = player.videoSize.takeIf { it.width > 0 && it.height > 0 }?.let { Rational(it.width, it.height) } ?: videoAspect
        if (events.contains(Player.EVENT_TRACKS_CHANGED)) {
            applyAudioSelection()
            applySubtitleSelection()
        }
    }

    private fun applyAudioSelection() {
        val group = audioTrackOrdinal?.let(audioGroups()::getOrNull) ?: return
        if (group.isSelected) return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
    }

    private fun applySubtitleSelection() {
        val textGroups = groups(C.TRACK_TYPE_TEXT)
        val group = imageSubtitleOrdinal?.let(textGroups::getOrNull)
        if (group == null) imageCues = emptyList()
        val parameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, group == null)
        group?.takeUnless { it.isSelected }?.let { parameters.setOverrideForType(TrackSelectionOverride(it.mediaTrackGroup, 0)) }
        player.trackSelectionParameters = parameters.build()
    }

    private val embeddedSubtitleIndices: List<Int> =
        plan.version.streams.filter { it.type == StreamType.Subtitle && !it.isExternal }.map { it.index }

    private fun audioGroups(): List<Tracks.Group> = groups(C.TRACK_TYPE_AUDIO)

    // Media3 lists tracks by decoder; the group id keeps the order they have in the file
    private fun groups(type: Int): List<Tracks.Group> =
        player.currentTracks.groups.filter { it.type == type }.sortedBy { it.mediaTrackGroup.id.toIntOrNull() }
}

private fun createExoPlayer(
    context: Context,
    plan: PlaybackPlan,
    stream: PlaybackStream,
    bandwidthMeter: BandwidthMeter,
    syncClock: SyncClock,
    soundGate: SoundGate,
    dataSource: DataSource.Factory,
): ExoPlayer {
    val renderers = SyncedRenderersFactory(context, syncClock, soundGate)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        .setMediaCodecSelector(DolbyVisionCodecSelector(decodesDolbyVision = plan.videoPath == VideoPath.DolbyVisionPassthrough))
        .setEnableDecoderFallback(true)
    return ExoPlayer.Builder(context, renderers)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
        .setBandwidthMeter(bandwidthMeter)
        .setLoadControl(loadControl(context))
        .setAudioAttributes(movieAudioAttributes, true)
        .build()
        .apply { trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build() }
}

private fun loadControl(context: Context): LoadControl {
    val heapBytes = context.getSystemService(ActivityManager::class.java).memoryClass * BYTES_PER_MEGABYTE
    val bufferBytes = (heapBytes / BUFFER_SHARE_OF_HEAP).coerceAtMost(DefaultLoadControl.DEFAULT_MUXED_BUFFER_SIZE)
    return DefaultLoadControl.Builder().setTargetBufferBytes(bufferBytes).build()
}

private fun createCastPlayer(context: Context, stream: PlaybackStream): Player =
    RemoteCastPlayer.Builder(context).setMediaItemConverter(CastMediaItemConverter(stream)).build()

private fun Player.start(plan: PlaybackPlan, stream: PlaybackStream, output: PlaybackOutput) {
    setMediaItem(mediaItem(plan, stream, output), (stream.startSeconds * 1000).toLong())
    prepare()
    playWhenReady = true
}

internal val movieAudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

private fun mediaItem(plan: PlaybackPlan, stream: PlaybackStream, output: PlaybackOutput): MediaItem = MediaItem.Builder()
    .setUri(stream.endpoint.url)
    .setMimeType(mimeType(stream, output))
    .setMediaMetadata(metadata(plan.item))
    .build()

private fun mimeType(stream: PlaybackStream, output: PlaybackOutput): String? = when {
    stream.isTranscoded -> MimeTypes.APPLICATION_M3U8
    output == PlaybackOutput.GoogleCast -> MimeTypes.VIDEO_MP4
    else -> null
}

private fun metadata(item: studio.gooofy.arclight.core.model.MediaItem): MediaMetadata = MediaMetadata.Builder()
    .setTitle(item.title)
    .setArtist(item.playingLabel)
    .setArtworkUri((item.thumbUrl ?: item.posterUrl)?.let(Uri::parse))
    .build()

private fun Long.toSeconds(): Double = this / 1000.0

private class TransferCounter : TransferListener {
    private val transferred = AtomicLong()

    val bytes: Long get() = transferred.get()

    override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

    override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

    override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
        if (isNetwork) transferred.addAndGet(bytesTransferred.toLong())
    }

    override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit
}
