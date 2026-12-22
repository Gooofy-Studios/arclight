package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.storage.SessionStore

data class DeviceFacts(val appVersion: String, val model: String, val system: String)

class Diagnostics(private val sessions: SessionStore) {
    fun report(device: DeviceFacts, capabilities: DeviceCapabilities): String {
        val results = playbackTest(capabilities).map { group -> "${group.title}: ${group.formats.joinToString(", ", transform = ::summary)}" }
        return (listOf("Arclight ${device.appVersion}", "${device.model}, ${device.system}", "Servers: ${sessions.sessions.value.size}") + results).joinToString("\n")
    }

    private fun summary(format: TestedFormat): String {
        val notes = listOfNotNull(format.detail, format.result.lowercase().takeUnless { format.isDirect })
        return if (notes.isEmpty()) format.name else "${format.name} (${notes.joinToString(", ")})"
    }
}
