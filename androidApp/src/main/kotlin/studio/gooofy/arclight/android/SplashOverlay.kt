package studio.gooofy.arclight.android

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject
import studio.gooofy.arclight.features.library.domain.HomeReadiness
import studio.gooofy.arclight.features.settings.domain.AppearanceRepository
import studio.gooofy.arclight.ui.components.SplashHandoff
import studio.gooofy.arclight.ui.components.StaticTexture
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.components.staticDissolve
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.math.ceil

private const val EXIT_MS = 700
private const val COVER_SHARE = 0.12f
private const val CREAM_HOLD_SHARE = 0.55f
private const val COVER_WIDTH = 1.3f
private const val COVER_HEIGHT = 3f
private const val COVER_DENSITY = 0.45f
private const val COVER_ALPHA = 0.5f
private const val SOLID_SHARE = 0.3f
private const val GRAIN_START = 0.15f
private const val GRAIN_STEPS = 8
private const val STUCK_VIDEO_TIMEOUT_MS = 7_500L
private const val POSITION_POLL_MS = 50L
private const val LONGEST_HOME_WAIT_MS = 10_000L
private const val HOME_SETTLE_MS = 300L
private val splashBackground = Color(0xFF13100E)

@Composable
fun SplashOverlay(animates: Boolean) {
    var isDone by rememberSaveable { mutableStateOf(false) }
    if (isDone) return
    var isFading by remember { mutableStateOf(false) }
    var hasFinishedPlaying by remember { mutableStateOf(false) }
    val isHomeReady = rememberHomeReady()
    val exit by animateFloatAsState(
        if (isFading) 1f else 0f,
        tween(EXIT_MS, easing = FastOutSlowInEasing),
        finishedListener = {
            isDone = true
            SplashHandoff.finish()
        },
    )
    val startFade = { isFading = true }
    val reducesMotion = rememberReducesMotion()
    LaunchedEffect(isHomeReady, hasFinishedPlaying, SplashHandoff.isSkipped) {
        if (isHomeReady && (hasFinishedPlaying || SplashHandoff.isSkipped)) startFade()
    }
    BoxWithConstraints(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, enabled = !isFading) {}) {
        val landing = SplashHandoff.landing.takeUnless { reducesMotion }
        val logo = landing?.let { splashLogo(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()), it.width / it.height) }
        Box(Modifier.fillMaxSize().fizzleOut(reducesMotion) { exit }.background(splashBackground).clipToBounds()) {
            val finishPlaying = { hasFinishedPlaying = true }
            if (animates) SplashVideo(onFinishing = finishPlaying) else SplashStill(onFinishing = finishPlaying)
            logo?.let { LogoCover(it) { coverAlpha(exit) } }
        }
        if (landing != null && logo != null) FlyingWordmark(logo, landing) { exit }
        AnimatedVisibility(animates && isHomeReady && !isFading, Modifier.align(Alignment.BottomEnd), enter = fadeIn(), exit = fadeOut()) {
            SplashSkipButton(onClick = startFade)
        }
    }
}

private fun coverAlpha(exit: Float): Float = (exit / COVER_SHARE).coerceAtMost(1f)

@Composable
private fun LogoCover(logo: Rect, alpha: () -> Float) {
    val density = LocalDensity.current
    with(density) {
        StaticTexture(
            Modifier
                .offset { IntOffset((logo.center.x - logo.width * COVER_WIDTH / 2).toInt(), (logo.center.y - logo.height * COVER_HEIGHT / 2).toInt()) }
                .size((logo.width * COVER_WIDTH).toDp(), (logo.height * COVER_HEIGHT).toDp())
                .graphicsLayer {
                    this.alpha = alpha()
                    shape = OvalShape
                    clip = true
                }
                .background(splashBackground),
            density = COVER_DENSITY,
            alpha = COVER_ALPHA,
        )
    }
}

@Composable
private fun FlyingWordmark(start: Rect, landing: Rect, progress: () -> Float) {
    val isDark = ArclightTheme.isDark
    val density = LocalDensity.current
    val exit = progress()
    val travel = ((exit - COVER_SHARE) / (1f - COVER_SHARE)).coerceAtLeast(0f)
    val rect = lerp(start, landing, travel)
    val modifier = Modifier.offset { IntOffset(rect.left.toInt(), rect.top.toInt()) }
    val height = with(density) { rect.height.toDp() }
    Wordmark(modifier.alpha(creamAlpha(exit, isDark)), height, isDark = true)
    if (!isDark) Wordmark(modifier.alpha(travel), height)
}

private fun creamAlpha(exit: Float, keepsCream: Boolean): Float = when {
    exit < COVER_SHARE -> coverAlpha(exit)
    keepsCream || exit < CREAM_HOLD_SHARE -> 1f
    else -> 1f - (exit - CREAM_HOLD_SHARE) / (1f - CREAM_HOLD_SHARE)
}

private object OvalShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Generic(Path().apply { addOval(Rect(Offset.Zero, size)) })
}

@Composable
private fun splashLogo(screen: Size, landingAspect: Float): Rect {
    val isPhone = LocalConfiguration.current.isPhone
    val video = if (isPhone) Size(1290f, 2796f) else Size(2752f, 2752f)
    val center = if (isPhone) Offset(0.508f, 0.5f) else Offset(0.505f, 0.5f)
    val widthShare = if (isPhone) 0.787f else 0.49f
    val scale = maxOf(screen.width / video.width, screen.height / video.height)
    val drawn = Size(video.width * scale, video.height * scale)
    val origin = Offset((screen.width - drawn.width) / 2, (screen.height - drawn.height) / 2)
    val width = drawn.width * widthShare
    val height = width / landingAspect
    val middle = Offset(origin.x + drawn.width * center.x, origin.y + drawn.height * center.y)
    return Rect(middle.x - width / 2, middle.y - height / 2, middle.x + width / 2, middle.y + height / 2)
}

private fun Modifier.fizzleOut(reducesMotion: Boolean, progress: () -> Float): Modifier =
    if (reducesMotion) {
        graphicsLayer { alpha = 1 - progress() }
    } else {
        staticDissolve(solid = { solidLeft(progress()) }, grain = { grainLeft(progress()) })
    }

private fun solidLeft(progress: Float): Float = (1 - progress / SOLID_SHARE).coerceAtLeast(0f)

private fun grainLeft(progress: Float): Float {
    val thinned = ((progress - GRAIN_START) / (1 - GRAIN_START)).coerceIn(0f, 1f)
    return ceil((1 - thinned) * GRAIN_STEPS) / GRAIN_STEPS
}

@Composable
private fun rememberHomeReady(): Boolean {
    val readiness = koinInject<HomeReadiness>()
    var isReady by remember { mutableStateOf(false) }
    LaunchedEffect(readiness) {
        withTimeoutOrNull(LONGEST_HOME_WAIT_MS) {
            readiness.isReady.first { it }
            delay(HOME_SETTLE_MS)
        }
        isReady = true
    }
    return isReady
}

@Composable
private fun SplashSkipButton(onClick: () -> Unit) {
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
            .clickable(role = Role.Button, onClick = onClick)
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
private fun SplashVideo(onFinishing: () -> Unit) {
    val context = LocalContext.current
    val appearance = koinInject<AppearanceRepository>()
    val playsSound = rememberSaveable { appearance.claimSplashSound() }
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
    get() = duration != C.TIME_UNSET && currentPosition >= duration - EXIT_MS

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
