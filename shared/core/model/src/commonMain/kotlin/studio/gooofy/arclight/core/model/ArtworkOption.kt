package studio.gooofy.arclight.core.model

enum class ArtworkKind { Poster, Landscape, Backdrop, Logo }

data class ArtworkOption(val url: String, val previewUrl: String, val providerName: String?, val width: Int? = null, val height: Int? = null)

fun MediaItem.artworkUrl(kind: ArtworkKind): String? = when (kind) {
    ArtworkKind.Poster -> posterUrl
    ArtworkKind.Landscape -> thumbUrl
    ArtworkKind.Backdrop -> backdropUrl
    ArtworkKind.Logo -> logoUrl
}
