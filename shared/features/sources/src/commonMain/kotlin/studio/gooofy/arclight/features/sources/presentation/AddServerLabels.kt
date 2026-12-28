package studio.gooofy.arclight.features.sources.presentation

import studio.gooofy.arclight.core.model.DiscoveredServer
import studio.gooofy.arclight.core.model.LinkedServer
import studio.gooofy.arclight.core.model.SourceKind

object AddServerCopy {
    const val TITLE = "Add a source"
    const val MESSAGE = "Where your movies and shows live. You can add more later."
    const val FOUND = "Found on your network"
    const val SEARCHING = "Looking for servers"
    const val NONE_FOUND = "No new servers found"
    const val SEARCH_AGAIN = "Search again"

    val kinds: List<SourceKind> = listOf(SourceKind.Jellyfin, SourceKind.Emby, SourceKind.Plex)

    const val LINK_TITLE = "Link your Plex account"
    const val LINK_MESSAGE = "Open plex.tv/link on any device signed in to Plex and enter this code."
    const val LINK_WAITING = "Waiting for Plex. This page updates by itself."
    const val LINK_CONNECTING = "Connecting to your server"
    const val LINK_OPEN = "Open plex.tv/link"
    const val LINK_COPY = "Copy code"
    const val LINK_COPIED = "Copied"
    const val LINK_RETRY = "Try again"
    const val LINK_SERVERS_TITLE = "Choose a server"
    const val LINK_SERVERS_MESSAGE = "Your Plex account can open these servers."

    fun searchTitle(state: AddServerState) = when {
        state.isSearching -> SEARCHING
        state.discovered.isEmpty() -> NONE_FOUND
        else -> FOUND
    }

    fun connectTitle(kind: SourceKind) = "Connect to ${kind.label}"

    fun connectMessage(kind: SourceKind) = "Enter the address of your ${kind.label} server and your account."
}

val SourceKind.summary: String
    get() = when (this) {
        SourceKind.Emby -> "Server with a web dashboard"
        SourceKind.Jellyfin -> "Free, open-source server"
        SourceKind.Plex -> "Sign in with your Plex account"
    }

val LinkedServer.summary: String
    get() = owner?.let { "Shared by $it" } ?: "Your server"

val DiscoveredServer.summary: String
    get() = "${kind.label}, ${address.substringAfter("://")}"
