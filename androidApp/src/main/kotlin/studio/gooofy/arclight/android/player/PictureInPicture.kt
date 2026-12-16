package studio.gooofy.arclight.android.player

import android.app.PictureInPictureParams
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer

private val MIN_ASPECT = Rational(100, 239)
private val MAX_ASPECT = Rational(239, 100)

@Composable
fun rememberPictureInPicture(engine: PlaybackEngine): Boolean {
    val activity = LocalActivity.current as? ComponentActivity ?: return false
    var isActive by remember { mutableStateOf(activity.isInPictureInPictureMode) }

    DisposableEffect(activity) {
        val modeListener = Consumer<PictureInPictureModeChangedInfo> { isActive = it.isInPictureInPictureMode }
        val leaveListener = Runnable { if (engine.isPlaying) activity.enterPictureInPictureMode(pictureInPictureParams(engine, autoEnter = false)) }
        activity.addOnPictureInPictureModeChangedListener(modeListener)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) activity.addOnUserLeaveHintListener(leaveListener)
        onDispose {
            activity.removeOnPictureInPictureModeChangedListener(modeListener)
            activity.removeOnUserLeaveHintListener(leaveListener)
            activity.setPictureInPictureParams(pictureInPictureParams(engine, autoEnter = false))
        }
    }
    LaunchedEffect(engine) {
        snapshotFlow { engine.isPlaying to engine.videoAspect }
            .collect { (isPlaying, _) -> activity.setPictureInPictureParams(pictureInPictureParams(engine, autoEnter = isPlaying)) }
    }
    return isActive
}

fun enterPictureInPicture(activity: ComponentActivity, engine: PlaybackEngine) {
    activity.enterPictureInPictureMode(pictureInPictureParams(engine, autoEnter = engine.isPlaying))
}

private fun pictureInPictureParams(engine: PlaybackEngine, autoEnter: Boolean): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder()
    engine.videoAspect?.takeIf { it > MIN_ASPECT && it < MAX_ASPECT }?.let(builder::setAspectRatio)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setAutoEnterEnabled(autoEnter).setSeamlessResizeEnabled(true)
    return builder.build()
}
