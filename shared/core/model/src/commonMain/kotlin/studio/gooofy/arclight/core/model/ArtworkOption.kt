package studio.gooofy.arclight.core.model

enum class ArtworkKind { Poster, Backdrop, Logo }

data class ArtworkOption(val url: String, val previewUrl: String, val providerName: String?, val width: Int? = null, val height: Int? = null)
