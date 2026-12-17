package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.features.cast.domain.CastInvitation

object CastInvitationCopy {
    const val ACCEPT = "Play"
    const val DECLINE = "Decline"

    fun title(invitation: CastInvitation): String = "Play from ${invitation.senderName.ifEmpty { "another device" }}?"

    fun detail(invitation: CastInvitation): String =
        "${invitation.title.ifEmpty { "A video" }} will replace what's playing here."
}
