package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion

enum class SubtitleTiming { Always, OtherLanguages }

data class SubtitleLanguageSetting(val language: AudioLanguage? = null, val timing: SubtitleTiming = SubtitleTiming.Always)

sealed interface SubtitleChoice {
    data object Off : SubtitleChoice
    data class Track(val language: String?, val title: String?, val isForced: Boolean) : SubtitleChoice
}

data class SubtitleRules(val remembered: SubtitleChoice? = null, val setting: SubtitleLanguageSetting = SubtitleLanguageSetting()) {
    fun streamIndex(version: MediaVersion, audioStreamIndex: Int?): Int? {
        val tracks = version.playableSubtitles
        return when (remembered) {
            SubtitleChoice.Off -> null
            is SubtitleChoice.Track -> (tracks.closestTo(remembered) ?: automatic(version, tracks, audioStreamIndex))?.index
            null -> automatic(version, tracks, audioStreamIndex)?.index
        }
    }

    private fun automatic(version: MediaVersion, tracks: List<MediaStream>, audioStreamIndex: Int?): MediaStream? {
        val audioLanguage = version.audio.firstOrNull { it.index == audioStreamIndex }?.language
        return setting.language?.takeIf { setting.appliesTo(audioLanguage) }?.let(tracks::fullTrackIn) ?: tracks.firstOrNull { it.isForced }
    }
}

internal fun PlaybackPreferences.subtitleRules(item: MediaItem) = SubtitleRules(rememberedSubtitle(item.subtitleKey), subtitleLanguage.value)

internal fun PlaybackPreferences.rememberSubtitle(item: MediaItem, version: MediaVersion, streamIndex: Int?) {
    val track = version.playableSubtitles.firstOrNull { it.index == streamIndex }
    setRememberedSubtitle(item.subtitleKey, track?.let { SubtitleChoice.Track(it.language, it.title, it.isForced) } ?: SubtitleChoice.Off)
}

internal val MediaVersion.playableSubtitles: List<MediaStream>
    get() = (textSubtitles + imageSubtitles).sortedBy { it.index }

private fun SubtitleLanguageSetting.appliesTo(audioLanguage: String?): Boolean = when (timing) {
    SubtitleTiming.Always -> true
    SubtitleTiming.OtherLanguages -> audioLanguage != null && audioLanguage.lowercase() !in UNKNOWN_LANGUAGES && language?.matches(audioLanguage) == false
}

private fun List<MediaStream>.closestTo(choice: SubtitleChoice.Track): MediaStream? =
    filter { it.isForced == choice.isForced && isSameLanguage(it.language, choice.language) && (choice.language != null || it.title == choice.title) }
        .maxWithOrNull(compareBy({ it.title == choice.title }, { isSpecialized(it.title) == isSpecialized(choice.title) }, { -it.index }))

private fun List<MediaStream>.fullTrackIn(language: AudioLanguage): MediaStream? =
    filter { !it.isForced && language.matches(it.language) }
        .maxWithOrNull(compareBy({ !isSpecialized(it.title) }, { it.isDefault }, { it.isTextSubtitle }, { -it.index }))

private fun isSameLanguage(first: String?, second: String?): Boolean =
    first.equals(second, ignoreCase = true) || AudioLanguage.find(first)?.matches(second) == true

private fun isSpecialized(title: String?): Boolean = title?.contains(SPECIALIZED_TITLE) == true

private val SPECIALIZED_TITLE = Regex("""\b(sdh|cc|hearing|signs?|songs?|commentary|forced)\b""", RegexOption.IGNORE_CASE)
private val UNKNOWN_LANGUAGES = setOf("", "und", "unk", "mis", "zxx")
