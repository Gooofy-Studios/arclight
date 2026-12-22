package studio.gooofy.arclight.core.model

import kotlinx.serialization.Serializable

const val MAIN_PROFILE_ID = "main"

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val avatar: Int = 0,
    val isKid: Boolean = false,
    val maxRating: ContentRating = ContentRating.PG,
    val pinHash: String? = null,
) {
    val isMain: Boolean get() = id == MAIN_PROFILE_ID
    val hasPin: Boolean get() = pinHash != null
    val ratingLimit: ContentRating? get() = maxRating.takeIf { isKid }

    companion object {
        const val AVATAR_COUNT = 4
        val Main = Profile(MAIN_PROFILE_ID, "Me")
    }
}

enum class ContentRating(val label: String) {
    G("G"),
    PG("PG"),
    PG13("PG-13"),
    R("R"),
}

data class ServerUser(val id: String, val name: String, val hasPassword: Boolean, val usesPin: Boolean = false) {
    val secretName: String get() = if (usesPin) "PIN" else "password"
}
