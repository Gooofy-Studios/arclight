package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.VersionOption

data class VersionKey(val sourceId: SourceId, val versionId: VersionId) {
    fun matches(option: VersionOption): Boolean = option.sourceId == sourceId && option.id == versionId

    companion object {
        fun of(option: VersionOption) = VersionKey(option.sourceId, option.id)
    }
}

data class VersionPick(
    val key: VersionKey? = null,
    val prefersBestCopy: Boolean = false,
    val isRemembered: Boolean = false,
) {
    companion object {
        val Default = VersionPick()
    }
}

fun interface SourceNames {
    fun nameOf(sourceId: SourceId): String?
}
