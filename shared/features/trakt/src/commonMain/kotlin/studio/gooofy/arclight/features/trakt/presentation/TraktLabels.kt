package studio.gooofy.arclight.features.trakt.presentation

import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktStatus

object TraktCopy {
    const val TITLE = "Trakt"
    const val SUMMARY = "Connect Trakt to keep your watch history the same in both places, and to add your watchlist and lists to Home."
    const val CONNECT = "Connect Trakt"
    const val CONNECTING = "Connecting"
    const val RECONNECT = "Sign in again"
    const val DISCONNECT = "Disconnect"
    const val DISCONNECT_TITLE = "Disconnect Trakt?"
    const val DISCONNECT_NOTE = "Watch history and lists stop updating. Nothing is removed from Trakt or your servers, and rows from Trakt stay hidden until you connect again."
    const val ACCOUNT_HEADER = "Connected account"
    const val SYNC_HEADER = "Watch history"
    const val SENDS = "Send to Trakt"
    const val SENDS_DETAIL = "What you watch in Arclight goes to your Trakt history"
    const val SENDS_MARKED = "Send titles you mark"
    const val SENDS_MARKED_DETAIL = "Also send titles you mark as watched yourself"
    const val RECEIVES = "Get from Trakt"
    const val RECEIVES_DETAIL = "What you watch on Trakt shows as watched on your servers"
    const val SYNC_NOW = "Sync now"
    const val SYNC_NOW_DETAIL = "Compare your servers with Trakt and add what's missing"
    const val SYNC_NOTE = "Sync now includes titles you marked and titles watched in other apps. If your server has its own Trakt plugin, turn off the plugin or Send to Trakt so plays aren't recorded twice."
    const val HISTORY_HEADER = "How it works"
    const val SENT = "Watched here"
    const val SENT_DETAIL = "Goes to your Trakt history"
    const val RECEIVED = "Watched on Trakt"
    const val RECEIVED_DETAIL = "Shows as watched on your servers"
    const val UNWATCHED = "Marked as unwatched"
    const val UNWATCHED_DETAIL = "Removes only the plays this device sent to Trakt"
    const val LISTS = "Lists on Home"
    const val LISTS_DETAIL = "Add your watchlist and lists as rows"
    const val PROFILE_NOTE = "Each profile connects its own Trakt account."
    const val NOTES = "Each profile connects its own Trakt account. If your server has its own Trakt plugin, turn it off so plays aren't sent twice."
    const val ATTRIBUTION = "Arclight uses Trakt but is not endorsed or certified by Trakt."
    const val UNAVAILABLE = "Trakt isn't available in this version of the app."
}

val TraktState.settingsValue: String?
    get() = when {
        !isConnected -> null
        needsReconnect -> "Sign in again"
        else -> "Connected"
    }

fun TraktState.statusLabel(isPro: Boolean): String = when {
    !isPro -> "Paused. Trakt needs Arclight Pro."
    needsReconnect || status == TraktStatus.SignedOut -> "Sign in again to keep updating"
    status == TraktStatus.Syncing -> "Updating"
    status == TraktStatus.Offline -> waitingLabel("Can't reach Trakt right now")
    status == TraktStatus.Busy -> waitingLabel("Trakt is busy, trying again soon")
    status == TraktStatus.LimitReached -> "Trakt isn't accepting changes. Check your account on trakt.tv."
    status == TraktStatus.ServersOffline -> waitingLabel("Can't reach all your servers, trying again soon")
    status == TraktStatus.Failed -> waitingLabel("Couldn't update, trying again soon")
    else -> waitingLabel("Up to date".takeIf { waiting == 0 })
}

val TraktError.text: String
    get() = when (this) {
        TraktError.Offline -> "Couldn't reach Trakt. Check your internet connection and try again."
        is TraktError.Busy -> "Trakt is busy. Try again in a moment."
        TraktError.LimitReached -> "Trakt didn't accept this account. Check it on trakt.tv."
        TraktError.SignedOut, TraktError.InvalidGrant, TraktError.Rejected, TraktError.Unknown -> "Couldn't connect to Trakt. Try again."
    }

private fun TraktState.waitingLabel(reason: String?): String {
    val changes = if (waiting == 1) "1 change" else "$waiting changes"
    return listOfNotNull(reason, "$changes waiting to send".takeIf { waiting > 0 }).joinToString(". ")
}
