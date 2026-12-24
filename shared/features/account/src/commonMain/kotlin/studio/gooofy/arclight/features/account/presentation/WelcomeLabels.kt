package studio.gooofy.arclight.features.account.presentation

object WelcomeCopy {
    const val NAME = "arclight"
    const val ADD_SERVER = "Add a server"
    const val HAS_ACCOUNT = "Already use Arclight?"
    const val ENTER_NUMBER = "Sign in with your account number"
    const val SIGN_IN_TITLE = "Welcome back"
    const val SIGN_IN_MESSAGE = "Sign in to bring your servers and settings to this device. On a device you already use, your number is in Settings, under Account and sync."
    const val NUMBER_LABEL = "Account number"
    const val FETCHING_TITLE = "Getting your servers"
    const val FETCHING_MESSAGE = "This usually takes a few seconds."
    const val RETRY = "Try again"
    const val GET_PRO = "Get Arclight Pro"

    fun tagline(isTablet: Boolean) = "Your own movies and shows, in the best picture and sound your ${if (isTablet) "tablet" else "phone"} can play."
}

val WelcomeProblem.title: String
    get() = when (this) {
        WelcomeProblem.NeedsPro -> "Syncing needs Arclight Pro"
        WelcomeProblem.NoServers -> "No servers yet"
        WelcomeProblem.ServersUnreachable -> "Can't reach your servers"
        WelcomeProblem.Offline -> "You're offline"
        WelcomeProblem.Unknown -> "Couldn't get your servers"
    }

val WelcomeProblem.message: String
    get() = when (this) {
        WelcomeProblem.NeedsPro -> "You're signed in, but this account doesn't have Pro, so your servers can't sync to this device. You can still add a server yourself."
        WelcomeProblem.NoServers -> "You're signed in, but this account doesn't have any servers. Add one to start watching."
        WelcomeProblem.ServersUnreachable -> "You're signed in, but none of your servers are answering. Check that they're on. If they only work at home, connect to your home Wi-Fi."
        WelcomeProblem.Offline -> "You're signed in. Check your internet connection and try again to get your servers."
        WelcomeProblem.Unknown -> "You're signed in, but something went wrong. Try again in a moment."
    }

val WelcomeProblem.fix: String?
    get() = when (this) {
        WelcomeProblem.NeedsPro -> WelcomeCopy.GET_PRO
        WelcomeProblem.NoServers -> null
        WelcomeProblem.ServersUnreachable, WelcomeProblem.Offline, WelcomeProblem.Unknown -> WelcomeCopy.RETRY
    }
