package studio.gooofy.arclight.android.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import studio.gooofy.arclight.core.player.PlaybackPlan

@Composable
fun Media3Player(plan: PlaybackPlan, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(plan) { createPlayer(context, plan) }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = modifier)
}

private fun createPlayer(context: android.content.Context, plan: PlaybackPlan): ExoPlayer {
    val endpoint = requireNotNull(plan.endpoint)
    val dataSource = DefaultHttpDataSource.Factory().setDefaultRequestProperties(endpoint.headers)
    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
        .build()
        .apply {
            setMediaItem(MediaItem.fromUri(endpoint.url), (plan.startSeconds * 1000).toLong())
            prepare()
            playWhenReady = true
        }
}
