package studio.gooofy.arclight.android

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val FADE_START_MS = 5_000L
private const val FADE_MS = 600
private const val STUCK_VIDEO_TIMEOUT_MS = 7_500L
private const val POSITION_POLL_MS = 50L
private val splashBackground = Color(0xFF13100E)

@Composable
fun SplashOverlay(showsSplash: Boolean, playsSound: Boolean) {
    var isDone by rememberSaveable { mutableStateOf(!showsSplash) }
    if (!isDone) SplashVideo(playsSound, onDone = { isDone = true })
}

@Composable
private fun SplashVideo(playsSound: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val player = remember { splashPlayer(context, playsSound) }
    var isFading by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        if (isFading) 0f else 1f,
        tween(FADE_MS),
        finishedListener = { onDone() },
    )

    DisposableEffect(player) {
        player.play()
        onDispose { player.release() }
    }
    LaunchedEffect(player) {
        withTimeoutOrNull(STUCK_VIDEO_TIMEOUT_MS) {
            while (player.currentPosition < FADE_START_MS) delay(POSITION_POLL_MS)
        }
        isFading = true
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .background(splashBackground)
            .clipToBounds()
            .clickable(interactionSource = null, indication = null, enabled = !isFading) {},
    ) {
        ContentFrame(
            player,
            Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Crop,
            shutter = { Box(Modifier.fillMaxSize().background(splashBackground)) },
        )
    }
}

private fun splashPlayer(context: Context, playsSound: Boolean): ExoPlayer {
    val video = if (context.resources.configuration.isPhone) R.raw.splash_phone else R.raw.splash_tablet
    val attributes = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()
    return ExoPlayer.Builder(context).build().apply {
        setAudioAttributes(attributes, false)
        volume = if (playsSound && !context.isSilenced) 1f else 0f
        setMediaItem(MediaItem.fromUri("android.resource://${context.packageName}/$video"))
        prepare()
    }
}

private val Context.isSilenced: Boolean
    get() = getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL
