package studio.gooofy.arclight.features.settings.presentation

import studio.gooofy.arclight.core.model.SourceKind

object AboutCopy {
    const val TITLE = "About and help"
    const val VERSION = "Version"
    const val WHATS_NEW = "What's new"
    const val CONTROLS = "Controls"
    const val CONTROLS_DETAIL = "Player gestures and keyboard shortcuts"
    const val CONTROLS_GESTURES = "Player gestures"
    const val CONTROLS_GESTURES_NOTE = "Turn skipping, swiping and holding on or off in Settings, Playback, Video player."
    const val CONTROLS_PLAYER_KEYS = "Player keys"
    const val CONTROLS_APP_KEYS = "App shortcuts"
    const val HELP = "Help and guides"
    const val FEEDBACK = "Send feedback"
    const val TROUBLESHOOTING = "Troubleshooting"
    const val PLAYBACK_TEST = "Playback test"
    const val PLAYBACK_TEST_DETAIL = "Checks what this device can play directly"
    const val DIAGNOSTICS = "Copy diagnostics"
    const val DIAGNOSTICS_DETAIL = "For bug reports. Contains no passwords or server addresses."
    const val COPIED = "Copied"
    const val CRASH_REPORTS = "Send crash reports"
    const val CRASH_REPORTS_DETAIL = "Helps fix crashes. Contains no account or server details."
    const val PRIVACY = "Privacy policy"
    const val TERMS = "Terms of use"
    const val LICENSES = "Open-source licenses"
    const val SOURCE_CODE = "Source code"

    fun versionTitle(version: String) = "Version $version"
}

object ServersCopy {
    const val TITLE = "Servers"
    const val ADD = "Add"
    const val SYNCED_NOTE = "Synced with your account, so they appear on your other devices too."
    const val LIBRARIES = "Libraries"
    const val UNIFIED_LIBRARY = "Unified library"
    const val MERGE_TITLES = "Merge the same title"
    const val MERGE_TITLES_NOTE = "Show one item when a movie is on more than one server"
    const val BEST_VERSION = "Pick the best version"
    const val BEST_VERSION_NOTE = "Choose the copy this device plays best"
    const val SEPARATE_LIBRARIES = "Show libraries separately"
    const val SEPARATE_LIBRARIES_NOTE = "Give each library on your servers its own place in the Library tab"
    const val ARTWORK = "Artwork"
    const val ARTWORK_NOTE = "Whose images to show when a title is on more than one server"
    const val NAME = "Name"
    const val SIGNED_IN_AS = "Signed in as"
    const val USERS_MESSAGE = "Pick the server user this profile watches as."
    const val ADDRESSES = "Addresses"
    const val ADDRESSES_NOTE = "Arclight tries the home address first, then the others, and remembers what works."
    const val AT_HOME = "At home"
    const val AWAY = "Away from home"
    const val ADD_ADDRESS = "Add an address"
    const val ADD_ADDRESS_MESSAGE = "Another way to reach this server, like its address away from home."
    const val ADD_ADDRESS_CONFIRM = "Add address"
    const val REMOVE_ADDRESS = "Remove address"
    const val REMOVE_ADDRESS_TITLE = "Remove this address?"
    const val REMOVE = "Remove server"
    const val REMOVE_CONFIRM = "Remove"

    fun removeAddressMessage(url: String) = "Arclight stops using $url. You can add it again later."

    fun removeTitle(name: String) = "Remove $name?"

    fun connecting(kind: SourceKind) = "${kind.label}, connecting"

    fun summary(kind: SourceKind, libraryCount: Int) = "${kind.label}, " + if (libraryCount == 1) "1 library" else "$libraryCount libraries"

    const val REMOVE_MESSAGE = "Its movies and shows disappear from Arclight on all your devices. Nothing is deleted from the server, and your watch history stays there."
}
