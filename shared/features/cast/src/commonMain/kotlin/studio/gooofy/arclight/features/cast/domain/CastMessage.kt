package studio.gooofy.arclight.features.cast.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class CastAccount {
    @SerialName("match") Match,
    @SerialName("unsaved") Unsaved,
    @SerialName("sign_in") SignIn,
}

@Serializable
sealed interface CastMessage {
    @Serializable
    @SerialName("play")
    data class Play(
        val serverId: String,
        val itemId: String,
        val versionId: String? = null,
        val positionSeconds: Double = 0.0,
        val audioStreamIndex: Int? = null,
        val subtitleStreamIndex: Int? = null,
        val playlistId: String? = null,
        val senderName: String = "",
        val title: String = "",
        val userId: String = "",
        val userName: String = "",
        val account: CastAccount = CastAccount.Match,
    ) : CastMessage

    @Serializable
    @SerialName("resume")
    data object Resume : CastMessage

    @Serializable
    @SerialName("pause")
    data object Pause : CastMessage

    @Serializable
    @SerialName("seek")
    data class Seek(val seconds: Double) : CastMessage

    @Serializable
    @SerialName("audio")
    data class SelectAudio(val streamIndex: Int) : CastMessage

    @Serializable
    @SerialName("subtitle")
    data class SelectSubtitle(val streamIndex: Int? = null) : CastMessage

    @Serializable
    @SerialName("volume")
    data class SetVolume(val level: Double) : CastMessage

    @Serializable
    @SerialName("stop")
    data object Stop : CastMessage

    @Serializable
    @SerialName("status")
    data class Status(
        val itemId: String,
        val positionSeconds: Double,
        val durationSeconds: Double,
        val isPlaying: Boolean,
        val audioStreamIndex: Int? = null,
        val subtitleStreamIndex: Int? = null,
        val volume: Double? = null,
    ) : CastMessage

    @Serializable
    @SerialName("declined")
    data object Declined : CastMessage

    @Serializable
    @SerialName("account_differs")
    data class AccountDiffers(val userName: String) : CastMessage

    @Serializable
    @SerialName("sign_in_cancelled")
    data object SignInCancelled : CastMessage

    @Serializable
    @SerialName("unavailable")
    data object Unavailable : CastMessage

    @Serializable
    @SerialName("stopped")
    data class Stopped(val itemId: String) : CastMessage
}

internal val castJson = Json {
    ignoreUnknownKeys = true
    classDiscriminator = "type"
}

internal fun CastMessage.encoded(): String = castJson.encodeToString(CastMessage.serializer(), this)

internal fun decodeCastMessage(line: String): CastMessage? =
    runCatching { castJson.decodeFromString(CastMessage.serializer(), line) }.getOrNull()
