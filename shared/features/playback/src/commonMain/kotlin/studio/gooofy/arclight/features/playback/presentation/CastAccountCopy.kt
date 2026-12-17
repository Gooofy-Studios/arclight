package studio.gooofy.arclight.features.playback.presentation

object CastAccountCopy {
    const val PLAY_UNSAVED = "Play without saving"
    const val CANCEL = "Cancel"

    fun title(choice: CastAccountChoice): String = "${choice.deviceName} is signed in as ${choice.signedInAs}"

    fun detail(choice: CastAccountChoice): String =
        "Sign in as ${choice.userName} on ${choice.deviceName} to save your watch history, or play without saving it."

    fun signIn(choice: CastAccountChoice): String = "Sign in on ${choice.deviceName}"
}
