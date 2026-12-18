package studio.gooofy.arclight.features.settings.presentation

object SettingsCopy {
    const val COMING_SOON = "Coming soon"
}

object TraktCopy {
    const val TITLE = "Trakt"
    const val SUMMARY = "Connecting Trakt to keep your watch history and lists in step is coming in a later update."
}

object AboutCopy {
    const val TITLE = "About and help"
    const val VERSION = "Version"
    const val WHATS_NEW = "What's new"
    const val HELP = "Help and guides"
    const val FEEDBACK = "Send feedback"
    const val TROUBLESHOOTING = "Troubleshooting"
    const val PLAYBACK_TEST = "Playback test"
    const val PLAYBACK_TEST_DETAIL = "Checks what this device can play directly"
    const val DIAGNOSTICS = "Copy diagnostics"
    const val DIAGNOSTICS_DETAIL = "For bug reports. Contains no passwords."
    const val PRIVACY = "Privacy policy"
    const val TERMS = "Terms of use"
    const val LICENSES = "Open-source licenses"
}

object ServersCopy {
    const val TITLE = "Servers and shares"
    const val ADD = "Add"
    const val SYNCED_NOTE = "Synced with your account, so they appear on your other devices too."
    const val LIBRARIES = "Libraries"
    const val NAME = "Name"
    const val REMOVE = "Remove server"
    const val REMOVE_CONFIRM = "Remove"

    fun removeTitle(name: String) = "Remove $name?"

    fun summary(libraryCount: Int) = if (libraryCount == 1) "Emby, 1 library" else "Emby, $libraryCount libraries"

    const val REMOVE_MESSAGE = "Its movies and shows disappear from Arclight on all your devices. Nothing is deleted from the server, and your watch history stays there."
}
