package studio.gooofy.arclight.core.model

import kotlinx.serialization.Serializable

enum class SourceKind { Emby }

@Serializable
data class SourceSession(
    val sourceId: SourceId,
    val kind: SourceKind,
    val name: String,
    val baseUrl: String,
    val userId: String,
    val accessToken: String,
    val deviceId: String,
    val username: String? = null,
    val password: String? = null,
)

data class AuthRequest(
    val baseUrl: String,
    val username: String,
    val password: String,
    val deviceId: String,
)
