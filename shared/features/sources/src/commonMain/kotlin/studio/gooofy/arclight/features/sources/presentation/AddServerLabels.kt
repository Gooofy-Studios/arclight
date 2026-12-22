package studio.gooofy.arclight.features.sources.presentation

import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.SourceKind

object AddServerCopy {
    const val TITLE = "Add a source"
    const val MESSAGE = "Where your movies and shows live. You can add more later."
    const val FOUND = "Found on your network"
    const val SEARCHING = "Looking for servers"

    val kinds: List<SourceKind> = listOf(SourceKind.Jellyfin, SourceKind.Emby)

    fun connectTitle(kind: SourceKind) = "Connect to ${kind.label}"

    fun connectMessage(kind: SourceKind) = "Enter the address of your ${kind.label} server and your account."
}

val SourceKind.summary: String
    get() = when (this) {
        SourceKind.Emby -> "Server with a web dashboard"
        SourceKind.Jellyfin -> "Free, open-source server"
    }

val DiscoveredServer.summary: String
    get() = "${kind.label}, ${address.substringAfter("://")}"
