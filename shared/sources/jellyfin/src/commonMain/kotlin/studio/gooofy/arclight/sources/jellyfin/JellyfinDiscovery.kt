package studio.gooofy.arclight.sources.jellyfin

import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.sources.embycommon.BroadcastDiscovery

fun jellyfinDiscovery(): ServerDiscovery = BroadcastDiscovery(SourceKind.Jellyfin, "Who is JellyfinServer?")
