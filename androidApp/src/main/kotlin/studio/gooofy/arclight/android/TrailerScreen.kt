package studio.gooofy.arclight.android

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import studio.gooofy.arclight.android.player.PlayerOrientation
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace

@Composable
fun TrailerScreen(videoId: String, onClose: () -> Unit) {
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    val isPhone = LocalConfiguration.current.isPhone
    val activity = LocalActivity.current
    val close = {
        if (isPhone) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onClose()
    }
    if (isPhone) PlayerOrientation(isPortrait = false)
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        AndroidView(
            factory = { context -> youTubeWebView(context, videoId, onFullscreen = { fullscreenView = it }) },
            onRelease = { it.destroy() },
            modifier = Modifier.align(Alignment.Center).aspectRatio(16f / 9f, matchHeightConstraintsFirst = true),
        )
        CircleButton(ArclightIcons.X, "Close", close, Modifier.safeDrawingPadding().padding(ArclightSpace.l))
        fullscreenView?.let { view -> AndroidView(factory = { view }, modifier = Modifier.fillMaxSize()) }
    }
    BackHandler { if (fullscreenView != null) fullscreenView = null else close() }
}

@SuppressLint("SetJavaScriptEnabled")
private fun youTubeWebView(context: Context, videoId: String, onFullscreen: (View?) -> Unit) = WebView(context).apply {
    setBackgroundColor(Color.BLACK)
    settings.javaScriptEnabled = true
    settings.mediaPlaybackRequiresUserGesture = false
    webChromeClient = object : WebChromeClient() {
        override fun onShowCustomView(view: View, callback: CustomViewCallback) = onFullscreen(view)
        override fun onHideCustomView() = onFullscreen(null)
    }
    loadDataWithBaseURL("https://${context.packageName}", embedPage(videoId), "text/html", "utf-8", null)
}

private fun embedPage(videoId: String) = """
    <!DOCTYPE html>
    <html><head><meta name="viewport" content="width=device-width, initial-scale=1">
    <style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>
    </head><body>
    <iframe src="https://www.youtube-nocookie.com/embed/$videoId?playsinline=1&autoplay=1&rel=0"
      allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen
      referrerpolicy="strict-origin-when-cross-origin"></iframe>
    </body></html>
""".trimIndent()
