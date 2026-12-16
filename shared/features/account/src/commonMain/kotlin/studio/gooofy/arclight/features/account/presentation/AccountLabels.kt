package studio.gooofy.arclight.features.account.presentation

import studio.gooofy.arclight.features.account.domain.AccountError

object AccountCopy {
    const val TITLE = "Account"
    const val SIGNED_OUT_SUMMARY = "An account lets Pro and, soon, your servers and settings follow you to your other devices. It's just a number: no email, no password."
    const val CREATE = "Create account number"
    const val SIGN_IN_HEADER = "Already have one?"
    const val ENTRY_PLACEHOLDER = "1234 5678 9012 3456"
    const val SIGN_IN = "Sign in"
    const val NUMBER_HEADER = "Your account number"
    const val SAVE_NOTE = "Save this number somewhere safe, like a password manager. It's the only way into your account, and we can't recover it."
    const val SIGNED_IN_NOTE = "Enter this number on your other devices to sign in. Anyone who has it can use your account."
    const val COPY = "Copy number"
    const val SIGN_OUT = "Sign out"
    const val SIGN_OUT_NOTE = "Signing out keeps everything on this device. Make sure you've saved your number first."
}

val AccountState.buttonLabel: String
    get() = when (activity) {
        AccountActivity.Creating -> "Creating"
        AccountActivity.SigningIn -> "Signing in"
        AccountActivity.SigningOut -> "Signing out"
        null -> ""
    }

val AccountState.settingsValue: String
    get() = if (account != null) "Signed in" else "Not signed in"

val AccountError.text: String
    get() = when (this) {
        AccountError.NotFound -> "There's no account with that number. Check the digits and try again."
        AccountError.TooManyAttempts -> "Too many new accounts from this network. Try again in an hour."
        AccountError.Network -> "Couldn't connect. Check your internet connection and try again."
        AccountError.Unavailable -> "Accounts aren't available in this version of the app."
        AccountError.Unknown -> "Something went wrong. Try again in a moment."
    }
