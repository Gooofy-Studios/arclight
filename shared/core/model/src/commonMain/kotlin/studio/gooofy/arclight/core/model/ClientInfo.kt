package studio.gooofy.arclight.core.model

data class ClientInfo(
    val appName: String,
    val appVersion: String,
    val deviceName: String,
    val languageCode: String,
    val isDebugBuild: Boolean = false,
)
