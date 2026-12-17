package studio.gooofy.arclight.features.playback.presentation

object LoadingMessage {
    private const val FIRST_SECONDS = 2.0
    private const val SECOND_SECONDS = 6.0
    private const val SLOW_SECONDS = 15.0

    fun text(elapsedSeconds: Double, isConverted: Boolean, hasStarted: Boolean): String? = when {
        elapsedSeconds < FIRST_SECONDS -> null
        hasStarted -> if (elapsedSeconds < SLOW_SECONDS) "Buffering" else "Still buffering. Your connection may be slow."
        elapsedSeconds < SECOND_SECONDS -> "Connecting to your server"
        elapsedSeconds < SLOW_SECONDS -> if (isConverted) "Your server is converting the video" else "Loading the video"
        else -> "This is taking longer than usual. Your server may be busy."
    }
}
