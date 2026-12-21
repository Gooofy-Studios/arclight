package studio.gooofy.arclight.android

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject
import studio.gooofy.arclight.features.library.domain.HomeReadiness
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val DRAIN_MS = 450
private const val DRAINED_LIFT = 0.42f
private const val SOLID_SHARE = 0.75f
private const val MASK_REACH = 1.4f
private const val STUCK_VIDEO_TIMEOUT_MS = 7_500L
private const val POSITION_POLL_MS = 50L
private const val LONGEST_HOME_WAIT_MS = 10_000L
private val splashBackground = Color(0xFF13100E)

@Composable
fun SplashOverlay(animates: Boolean, playsSound: Boolean) {
    var isDone by rememberSaveable { mutableStateOf(false) }
    if (isDone) return
    var isFading by remember { mutableStateOf(false) }
    var hasFinishedPlaying by remember { mutableStateOf(false) }
    val isHomeReady = rememberHomeReady()
    val drain by animateFloatAsState(
        if (isFading) 1f else 0f,
        tween(DRAIN_MS, easing = FastOutLinearInEasing),
        finishedListener = { isDone = true },
    )
    val startFade = { isFading = true }
    LaunchedEffect(isHomeReady, hasFinishedPlaying) {
        if (isHomeReady && hasFinishedPlaying) startFade()
    }
    Box(
        Modifier
            .fillMaxSize()
            .drainUpward { drain }
            .background(splashBackground)
            .clipToBounds()
            .clickable(interactionSource = null, indication = null, enabled = !isFading) {},
    ) {
        val finishPlaying = { hasFinishedPlaying = true }
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = -size.height * DRAINED_LIFT * drain }) {
            if (animates) SplashVideo(playsSound, onFinishing = finishPlaying) else SplashStill(onFinishing = finishPlaying)
        }
        AnimatedVisibility(animates && isHomeReady, Modifier.align(Alignment.BottomEnd), enter = fadeIn(), exit = fadeOut()) {
            SplashSkipButton(enabled = !isFading, onClick = startFade)
        }
    }
}

private fun Modifier.drainUpward(drain: () -> Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val reach = size.height * MASK_REACH * (1 - drain())
        drawRect(
            Brush.verticalGradient(0f to Color.Black, SOLID_SHARE to Color.Black, 1f to Color.Transparent, startY = 0f, endY = reach.coerceAtLeast(1f)),
            blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun rememberHomeReady(): Boolean {
    val readiness = koinInject<HomeReadiness>()
    val isReady by readiness.isReady.collectAsState()
    var hasGivenUp by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LONGEST_HOME_WAIT_MS)
        hasGivenUp = true
    }
    return isReady || hasGivenUp
}

@Composable
private fun SplashSkipButton(enabled: Boolean, onClick: () -> Unit) {
    Text(
        "Skip",
        style = ArclightTheme.typography.button,
        color = Color.White,
        modifier = Modifier
            .safeDrawingPadding()
            .padding(ArclightSpace.l)
            .height(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .wrapContentHeight()
            .padding(horizontal = ArclightSpace.l),
    )
}

@Composable
private fun SplashStill(onFinishing: () -> Unit) {
    val still = if (LocalConfiguration.current.isPhone) R.drawable.splash_phone_still else R.drawable.splash_tablet_still
    Image(painterResource(still), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    LaunchedEffect(Unit) { onFinishing() }
}

@Composable
private fun SplashVideo(playsSound: Boolean, onFinishing: () -> Unit) {
    val context = LocalContext.current
    val player = remember { splashPlayer(context, playsSound) }

    DisposableEffect(player) {
        player.play()
        onDispose { player.release() }
    }
    LaunchedEffect(player) {
        withTimeoutOrNull(STUCK_VIDEO_TIMEOUT_MS) {
            while (!player.isFadeDue) delay(POSITION_POLL_MS)
        }
        onFinishing()
    }

    ContentFrame(
        player,
        Modifier.fillMaxSize(),
        surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        contentScale = ContentScale.Crop,
        shutter = { Box(Modifier.fillMaxSize().background(splashBackground)) },
    )
}

private val ExoPlayer.isFadeDue: Boolean
    get() = duration != C.TIME_UNSET && currentPosition >= duration - DRAIN_MS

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
