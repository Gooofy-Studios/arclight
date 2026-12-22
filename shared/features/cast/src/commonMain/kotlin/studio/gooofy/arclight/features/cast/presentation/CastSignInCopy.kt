package studio.gooofy.arclight.features.cast.presentation

import studio.gooofy.arclight.features.cast.data.CastSignIn

object CastSignInCopy {
    const val SIGN_IN = "Sign in"
    const val CANCEL = "Cancel"

    fun secretLabel(request: CastSignIn): String = if (request.usesPin) "PIN" else "Password"

    fun failed(request: CastSignIn): String =
        "Couldn't sign in. Check the ${if (request.usesPin) "PIN" else "password"} and try again."

    fun title(request: CastSignIn): String = "Sign in as ${request.userName}?"

    fun detail(request: CastSignIn): String =
        "${request.senderName} wants to play on this device as ${request.userName} on ${request.serverName}. " +
            "This sign-in is only used for the cast."
}
