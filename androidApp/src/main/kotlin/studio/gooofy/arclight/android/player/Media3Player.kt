package studio.gooofy.arclight.android.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.SubtitleTrack
import kotlin.time.Duration.Companion.seconds

private val PROGRESS_POLL_INTERVAL = 1.seconds

@Composable
fun Media3Player(plan: PlaybackPlan, onProgress: (Double, Boolean) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(plan) { createPlayer(context, plan) }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(player) { pollProgress(player, onProgress) }
    AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = modifier)
}

private suspend fun pollProgress(player: ExoPlayer, onProgress: (Double, Boolean) -> Unit) {
    while (true) {
        onProgress(player.currentPosition / 1000.0, player.isPlaying)
        delay(PROGRESS_POLL_INTERVAL)
    }
}

private fun createPlayer(context: android.content.Context, plan: PlaybackPlan): ExoPlayer {
    val endpoint = requireNotNull(plan.endpoint)
    val dataSource = DefaultHttpDataSource.Factory().setDefaultRequestProperties(endpoint.headers)
    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
        .build()
        .apply {
            setMediaItem(mediaItem(plan, endpoint.url), (plan.startSeconds * 1000).toLong())
            prepare()
            playWhenReady = true
        }
}

private fun mediaItem(plan: PlaybackPlan, url: String): MediaItem = MediaItem.Builder()
    .setUri(url)
    .setSubtitleConfigurations(plan.subtitleTracks.filter { it.isExternal }.map(::subtitleConfiguration))
    .build()

private fun subtitleConfiguration(track: SubtitleTrack) = MediaItem.SubtitleConfiguration.Builder(Uri.parse(track.endpoint.url))
    .setMimeType(MimeTypes.APPLICATION_SUBRIP)
    .setLabel(track.label)
    .setSelectionFlags(if (track.isForced) C.SELECTION_FLAG_FORCED else 0)
    .build()
