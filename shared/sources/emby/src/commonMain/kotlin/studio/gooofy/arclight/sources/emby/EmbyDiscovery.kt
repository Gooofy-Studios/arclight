package studio.gooofy.arclight.sources.emby

import studio.gooofy.arclight.core.model.ServerDiscovery
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.sources.embycommon.BroadcastDiscovery

fun embyDiscovery(): ServerDiscovery = BroadcastDiscovery(SourceKind.Emby, "who is EmbyServer?")
