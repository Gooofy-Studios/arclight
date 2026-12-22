package studio.gooofy.arclight.android.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlin.math.roundToInt

private const val HAPTIC_STEP = 0.1f
private const val FULL_VOLUME = 1f
private const val BOOSTED_VOLUME = 2f
private const val UNMUTED_VOLUME = 0.5f
private const val MAX_SYSTEM_BRIGHTNESS = 255f

@Composable
fun rememberSystemLevels(): SystemLevels? {
    val activity = LocalActivity.current ?: return null
    val levels = remember(activity) { SystemLevels(activity) }
    DisposableEffect(levels) { onDispose(levels::restoreBrightness) }
    return levels
}

class SystemLevels(private val activity: Activity) {
    private val audio = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val haptics = SteppedHaptics(activity.window.decorView, HAPTIC_STEP)
    private var startValue = 0f
    private var allowsBoost = false
    private var onBoost: (Float) -> Unit = {}
    private var boost = FULL_VOLUME
    private var mutedVolume = UNMUTED_VOLUME

    fun begin(side: ScreenSide): Float {
        startValue = value(side)
        haptics.begin(startValue)
        return startValue
    }

    fun adjust(side: ScreenSide, delta: Float): Float = setLevel(side, startValue + delta)

    fun setLevel(side: ScreenSide, value: Float): Float {
        val level = value.coerceIn(0f, limit(side))
        set(side, level)
        haptics.play(level, isAtEdge = level <= 0f || level >= FULL_VOLUME)
        return level
    }

    fun step(side: ScreenSide, delta: Float): Float {
        begin(side)
        return adjust(side, delta)
    }

    fun stepSystemVolume(isUp: Boolean): Float {
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (isUp) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
        return volume()
    }

    fun toggleMute(): Float {
        val current = begin(ScreenSide.Volume)
        if (current <= 0f) return setLevel(ScreenSide.Volume, mutedVolume)
        mutedVolume = current
        return setLevel(ScreenSide.Volume, 0f)
    }

    fun limit(side: ScreenSide): Float = if (allowsBoost && !side.adjustsBrightness) BOOSTED_VOLUME else FULL_VOLUME

    fun allowBoost(allows: Boolean, onBoost: (Float) -> Unit) {
        allowsBoost = allows
        this.onBoost = onBoost
        setBoost(FULL_VOLUME)
    }

    fun restoreBrightness() {
        setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }

    private fun value(side: ScreenSide): Float =
        if (side.adjustsBrightness) activity.window.attributes.screenBrightness.takeIf { it >= 0 } ?: systemBrightness()
        else volume()

    private fun volume(): Float {
        val system = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVolume.toFloat()
        if (system < FULL_VOLUME) setBoost(FULL_VOLUME)
        return if (system < FULL_VOLUME) system else boost
    }

    private fun set(side: ScreenSide, level: Float) {
        if (side.adjustsBrightness) return setBrightness(level)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (minOf(level, FULL_VOLUME) * maxVolume).roundToInt(), 0)
        setBoost(maxOf(level, FULL_VOLUME))
    }

    private fun setBoost(gain: Float) {
        if (gain == boost) return
        boost = gain
        onBoost(gain)
    }

    private fun setBrightness(level: Float) {
        val window = activity.window
        window.attributes = window.attributes.apply { screenBrightness = level }
    }

    private fun systemBrightness(): Float =
        Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, MAX_SYSTEM_BRIGHTNESS.toInt() / 2) / MAX_SYSTEM_BRIGHTNESS

    private val maxVolume: Int get() = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

}

class SteppedHaptics(private val view: View, private val step: Float) {
    private var lastIndex = 0

    fun begin(value: Float) {
        lastIndex = index(value)
    }

    fun play(value: Float, isAtEdge: Boolean) {
        val index = index(value)
        if (index == lastIndex) return
        lastIndex = index
        view.performHapticFeedback(if (isAtEdge) edgeFeedback else HapticFeedbackConstants.CLOCK_TICK)
    }

    private fun index(value: Float): Int = (value / step).roundToInt()

    private val edgeFeedback: Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
}
