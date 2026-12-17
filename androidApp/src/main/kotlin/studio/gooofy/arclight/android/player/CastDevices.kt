package studio.gooofy.arclight.android.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.cast.Cast
import androidx.media3.cast.DefaultCastOptionsProvider
import androidx.mediarouter.app.MediaRouteChooserDialog
import androidx.mediarouter.app.MediaRouteControllerDialog
import androidx.mediarouter.media.MediaRouteSelector
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import studio.gooofy.arclight.features.playback.domain.CastProtocol
import studio.gooofy.arclight.features.playback.domain.CastReceiver

@Composable
fun rememberCastReceiver(): CastReceiver? {
    val context = LocalContext.current
    val cast = remember(context) { Cast.getSingletonInstance(context) }
    var receiver by remember(cast) { mutableStateOf(cast.currentCastSession?.receiver) }
    DisposableEffect(cast) {
        val listener = CastSessionListener { receiver = it?.receiver }
        cast.addSessionManagerListener(listener)
        onDispose { cast.removeSessionManagerListener(listener) }
    }
    return receiver
}

fun showCastDevices(context: Context) {
    val theme = androidx.media3.cast.R.style.AppThemeDialog
    val dialog = if (Cast.getSingletonInstance(context).currentCastSession != null) {
        MediaRouteControllerDialog(context, theme)
    } else {
        MediaRouteChooserDialog(context, theme).apply { routeSelector = castRouteSelector }
    }
    dialog.show()
}

private val castRouteSelector = MediaRouteSelector.Builder()
    .addControlCategory(CastMediaControlIntent.categoryForCast(DefaultCastOptionsProvider.APP_ID_DEFAULT_RECEIVER_WITH_DRM))
    .build()

private val CastSession.receiver: CastReceiver
    get() = CastReceiver(castDevice?.friendlyName ?: "your TV", CastProtocol.GoogleCast)

private class CastSessionListener(private val onChange: (CastSession?) -> Unit) : SessionManagerListener<CastSession> {
    override fun onSessionStarted(session: CastSession, sessionId: String) = onChange(session)

    override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = onChange(session)

    override fun onSessionEnded(session: CastSession, error: Int) = onChange(null)

    override fun onSessionSuspended(session: CastSession, reason: Int) = onChange(null)

    override fun onSessionStarting(session: CastSession) = Unit

    override fun onSessionStartFailed(session: CastSession, error: Int) = Unit

    override fun onSessionEnding(session: CastSession) = Unit

    override fun onSessionResuming(session: CastSession, sessionId: String) = Unit

    override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit
}
