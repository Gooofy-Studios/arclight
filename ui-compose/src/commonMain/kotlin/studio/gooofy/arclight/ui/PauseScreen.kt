package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.headline
import studio.gooofy.arclight.features.library.presentation.pausedLabel
import studio.gooofy.arclight.ui.components.LocalReducesMotion
import studio.gooofy.arclight.ui.components.DigitTileSize
import studio.gooofy.arclight.ui.components.RingPlayButton
import studio.gooofy.arclight.ui.components.RollingDigits
import studio.gooofy.arclight.ui.components.StaticTexture
import studio.gooofy.arclight.ui.components.TuningDial
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private val Dim = Color.Black.copy(alpha = 0.5f)
private val StaticSeeds = listOf(11, 23, 37)
private val StaticFrameTime = 420.milliseconds
private val LogoHeight = 64.dp
private val LogoWidth = 360.dp
private val PlaySize = 64.dp
private val ScreenInset = 28.dp
private val TagShape = RoundedCornerShape(5.dp)
private val CompactHeight = 500.dp
private val ClockLift = 70.dp
private val Tiles = DigitTileSize(44.dp, 68.dp, 52.sp)
private val CompactTiles = DigitTileSize(34.dp, 52.dp, 40.sp)
private val DialWidth = 420.dp
private val CompactDialWidth = 300.dp
private const val DIAL_TICKS = 28

@Composable
fun PauseScreen(item: MediaItem, positionSeconds: Double, durationSeconds: Double, clock: PauseClock, onPlay: () -> Unit) {
    val colors = ArclightTheme.colors
    val watched = (positionSeconds / durationSeconds.coerceAtLeast(1.0)).toFloat()
    BoxWithConstraints(Modifier.fillMaxSize().background(Dim)) {
        SlowStatic()
        PauseClockFace(clock, watched, isCompact = maxHeight < CompactHeight, Modifier.align(Alignment.Center).padding(bottom = ClockLift))
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(ScreenInset)) {
            Column(Modifier.align(Alignment.BottomStart), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
                Text(
                    "Paused".uppercase(),
                    style = ArclightTheme.typography.caption.copy(letterSpacing = 0.12.em, fontWeight = FontWeight.Bold),
                    color = colors.onAccent,
                    modifier = Modifier.background(colors.accent, TagShape).padding(horizontal = 7.dp, vertical = 2.dp),
                )
                val logo = item.logoUrl
                if (logo != null) {
                    Logo(logo, LogoHeight, Modifier, Alignment.CenterStart, maxWidth = LogoWidth)
                } else {
                    Text(item.headline, style = ArclightTheme.typography.largeTitle, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(item.pausedLabel((durationSeconds - positionSeconds).coerceAtLeast(0.0)), style = ArclightTheme.typography.secondary, color = Color.White.copy(alpha = 0.8f))
            }
            RingPlayButton(onPlay, Modifier.align(Alignment.BottomEnd), size = PlaySize, progress = watched)
        }
    }
}

class PauseClock(val now: String, val endsAt: String)

@Composable
private fun PauseClockFace(clock: PauseClock, watched: Float, isCompact: Boolean, modifier: Modifier) {
    val tiles = if (isCompact) CompactTiles else Tiles
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        RollingDigits(clock.now, tiles)
        TuningDial(DIAL_TICKS, (watched * (DIAL_TICKS - 1)).roundToInt().toFloat(), Modifier.padding(top = 22.dp).width(if (isCompact) CompactDialWidth else DialWidth))
        Text(
            "Ends at ${clock.endsAt}".uppercase(),
            style = ArclightTheme.typography.caption.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.2.em),
            color = ArclightTheme.colors.accentBright,
            modifier = Modifier.padding(top = 18.dp),
        )
    }
}

@Composable
private fun SlowStatic() {
    var frame by remember { mutableIntStateOf(0) }
    val reducesMotion = LocalReducesMotion.current
    LaunchedEffect(reducesMotion) {
        while (!reducesMotion) {
            delay(StaticFrameTime)
            frame = (frame + 1) % StaticSeeds.size
        }
    }
    StaticSeeds.forEachIndexed { index, seed ->
        StaticTexture(Modifier.fillMaxSize().alpha(if (index == frame) 1f else 0f), density = 0.25f, alpha = 0.3f, seed = seed)
    }
}
