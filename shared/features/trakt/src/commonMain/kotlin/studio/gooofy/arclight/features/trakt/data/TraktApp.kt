package studio.gooofy.arclight.features.trakt.data

data class TraktApp(val clientId: String, val userAgent: String, val redirectUri: String = REDIRECT_URI) {
    val isAvailable: Boolean get() = clientId.isNotEmpty()

    companion object {
        const val REDIRECT_URI = "https://gooofystudios.com/arclight/trakt"
    }
}
