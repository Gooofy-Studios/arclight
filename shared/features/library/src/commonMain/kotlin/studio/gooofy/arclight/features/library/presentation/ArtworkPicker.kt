package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.ArtworkKind
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.artworkUrl

data class ArtworkServer(val sourceId: SourceId, val name: String, val isSelected: Boolean = true)

data class ArtworkPicker(
    val item: MediaItem,
    val servers: List<ArtworkServer>,
    val copies: List<MediaItem> = emptyList(),
    val kind: ArtworkKind = ArtworkKind.Poster,
    val options: List<ArtworkOption>? = null,
    val selected: ArtworkOption? = null,
    val isSaving: Boolean = false,
    val error: String? = null,
) {
    val isLoading: Boolean get() = options == null && error == null
    val asksForServers: Boolean get() = servers.size > 1
    val currentUrl: String? get() = item.artworkUrl(kind)
    val note: String get() = listOfNotNull(LANDSCAPE_NOTE.takeIf { kind == ArtworkKind.Landscape }, sharingNote).joinToString(" ")
    private val sharingNote: String
        get() = if (asksForServers) {
            "Arclight always shows your pick. Everyone who uses the servers you save to will see it too."
        } else {
            "Everyone who uses ${servers.firstOrNull()?.name.orEmpty()} will see the change."
        }
    val canApply: Boolean get() = selected != null && servers.any { it.isSelected } && !isSaving
    val applyLabel: String get() = "Use this ${kind.noun}"
    val emptyMessage: String get() = "No ${kind.noun}s found"

    internal val targets: Set<SourceId> get() = servers.filter { it.isSelected }.map { it.sourceId }.toSet()

    internal fun changedNotice(failed: Set<SourceId>): String {
        val missed = servers.filter { it.sourceId in failed }.joinToString(" or ") { it.name }
        val changed = "${kind.noun.replaceFirstChar(Char::uppercase)} changed"
        return if (missed.isEmpty()) changed else "$changed, but not on $missed"
    }

    internal fun toggled(sourceId: SourceId) = copy(servers = servers.map { if (it.sourceId == sourceId) it.copy(isSelected = !it.isSelected) else it })

    private companion object {
        const val LANDSCAPE_NOTE = "Shown in Continue watching and landscape rows."
    }
}

val ArtworkKind.label: String get() = if (this == ArtworkKind.Landscape) "Wide" else name

val ArtworkOption.resolution: String?
    get() {
        val width = width?.takeIf { it > 0 } ?: return null
        val height = height?.takeIf { it > 0 } ?: return null
        return "$width × $height"
    }

private val ArtworkKind.noun: String get() = if (this == ArtworkKind.Landscape) "wide image" else name.lowercase()

internal val MediaItem.hasArtworkOptions: Boolean
    get() = type == MediaItemType.Movie || type == MediaItemType.Series || type == MediaItemType.Collection
