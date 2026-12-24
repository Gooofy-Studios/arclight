package studio.gooofy.arclight.features.account.presentation

import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.features.account.domain.SyncProgress
import kotlin.math.roundToInt

object AccountCopy {
    const val TITLE = "Account and sync"
    const val SIGNED_OUT_SUMMARY = "An account keeps your servers and settings the same on all your devices. Creating one needs Arclight Pro. It's just a code: no email, no password."
    const val CREATE = "Create account number"
    const val SIGN_IN_HEADER = "Already have one?"
    const val ENTRY_PLACEHOLDER = "7KQM 2XTD 9HRB 4VNP"
    const val SIGN_IN = "Sign in"
    const val NUMBER_HEADER = "Your account number"
    const val SHOW = "Show"
    const val HIDE = "Hide"
    const val COPY = "Copy"
    const val COPIED = "Account number copied"
    const val NEW_TITLE = "Here's your account number"
    const val NEW_SUMMARY = "It's how you sign in on other devices. There's no email or password, so keep it somewhere safe."
    const val LOSS_LEAD = "If you lose it,"
    const val SAVED = "I've saved it"
    const val SYNC_HEADER = "Sync"
    const val SYNCING = "Syncing"
    const val SYNC_NOW = "Sync now"
    const val SYNC_NOW_DETAIL = "Changes sync on their own. Use this if something looks out of date."
    const val SYNC_NOTE = "Server passwords and sign-ins are encrypted on this device with a key made from your account number. We can't read them."
    const val SIGN_OUT = "Sign out of this device"
    const val SIGN_OUT_KEEP = "Sign out and keep them"
    const val SIGN_OUT_REMOVE = "Sign out and remove them"
    const val SIGN_OUT_NOTE = "Do you want to keep the servers, profiles and Trakt sign-ins on this device? If you remove them, the ones that have synced come back when you sign in again. Make sure you've saved your number first."
    const val SWITCH_TITLE = "Keep what's on this device?"
    const val SWITCH_NOTE = "This device was last used with a different account. Its servers, profiles and Trakt sign-ins can be added to this account, or removed from this device. The other account won't change."
    const val SWITCH_ADD = "Add to this account"
    const val SWITCH_REMOVE = "Remove from this device"
    const val DELETE = "Delete account"
    const val DELETE_CONFIRM = "Delete"
    const val DELETE_NOTE = "Your account number and everything synced with it are deleted for good. What's on this device stays."
    private const val DELETE_PRO_NOTE = "Pro stays with the store account that bought it. Use Restore purchases to get it back."
    private const val DELETE_SUBSCRIPTION_NOTE = "This doesn't cancel your subscription. It keeps renewing until you cancel it in the store."

    fun lossNote(storeName: String) = "we can't recover it for you. Your purchases stay with your $storeName account either way."

    fun deleteMessage(isPro: Boolean, renews: Boolean) = listOfNotNull(
        DELETE_NOTE,
        DELETE_PRO_NOTE.takeIf { isPro },
        DELETE_SUBSCRIPTION_NOTE.takeIf { renews },
    ).joinToString("\n\n")
}

val SyncGroup.title: String
    get() = when (this) {
        SyncGroup.Servers -> "Servers and profiles"
        SyncGroup.Trakt -> "Trakt"
        SyncGroup.Home -> "Home screen"
        SyncGroup.Appearance -> "Appearance"
        SyncGroup.Playback -> "Playback"
        SyncGroup.Subtitles -> "Subtitles"
    }

val AccountNumber.masked: String
    get() = formatted.split(" ").mapIndexed { index, group -> if (index == 0 || index == lastGroup) group else MASK }.joinToString(" ")

val AccountNumber.twoLines: String
    get() = formatted.split(" ").chunked(2).joinToString("\n") { it.joinToString(" ") }

private val AccountNumber.lastGroup: Int get() = AccountNumber.LENGTH / GROUP_LENGTH - 1
private const val GROUP_LENGTH = 4
private const val MASK = "••••"

val AccountState.settingsValue: String
    get() = if (account != null) "On" else "Off"

val AccountError.text: String
    get() = when (this) {
        AccountError.NotFound -> "There's no account with that number. Check it and try again."
        AccountError.TooManyAttempts -> "Too many new accounts from this network. Try again in an hour."
        AccountError.NeedsPro -> "Creating an account needs Arclight Pro. If you already have it, use Restore purchases and try again."
        AccountError.PurchaseInUse -> "This purchase already has an account. Sign in with its number."
        AccountError.Network -> "Couldn't connect. Check your internet connection and try again."
        AccountError.Unavailable -> "Accounts aren't available in this version of the app."
        AccountError.Unknown -> "Something went wrong. Try again in a moment."
    }

val SyncProgress.countLabel: String
    get() = if (total == 0) "Starting" else "$done of $total"

val SyncProgress.percentLabel: String
    get() = "${(fraction * 100).roundToInt()}%"

