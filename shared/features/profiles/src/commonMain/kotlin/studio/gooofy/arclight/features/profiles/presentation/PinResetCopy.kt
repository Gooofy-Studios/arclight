package studio.gooofy.arclight.features.profiles.presentation

import studio.gooofy.arclight.core.model.ServerUser

object PinResetCopy {
    fun message(profileName: String, user: ServerUser): String =
        if (user.usesPin) {
            "Enter the PIN of ${user.name} in Plex Home. The Arclight PIN is then turned off."
        } else {
            "Enter the password $profileName uses to sign in to the server. The PIN is then turned off."
        }

    fun label(user: ServerUser): String = if (user.usesPin) "Plex PIN" else "Server password"

    fun wrong(user: ServerUser): String = "That ${user.secretName} didn't work."
}
