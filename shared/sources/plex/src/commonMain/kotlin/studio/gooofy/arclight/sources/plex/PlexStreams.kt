package studio.gooofy.arclight.sources.plex

import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.StreamEndpoint
import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.model.VersionId
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal data class StoredFile(val itemId: ItemId, val mediaIndex: Int, val part: PartDto) {
    fun stream(index: Int?): StreamDto? = part.indexedStreams.firstOrNull { it.first == index }?.second
}

internal class PlexStreams(private val plex: PlexClient) {
    private val selection = Mutex()

    suspend fun file(session: SourceSession, itemId: ItemId, versionId: VersionId): StoredFile {
        val media = plex.container(session, "/library/metadata/${itemId.value}").metadata.firstOrNull()?.media.orEmpty()
        val index = media.indexOfFirst { it.id.toString() == versionId.value }
        val part = media.getOrNull(index)?.parts?.firstOrNull() ?: throw AppException(AppError.Server(NOT_FOUND))
        return StoredFile(itemId, index, part)
    }

    fun original(session: SourceSession, file: StoredFile) =
        StreamEndpoint("${session.baseUrl}${file.part.key}?$TOKEN_PARAMETER=${session.accessToken}", emptyMap())

    suspend fun converted(session: SourceSession, file: StoredFile, request: TranscodeRequest): StreamEndpoint = selection.withLock {
        val burned = file.stream(request.burnedSubtitleIndex)
        select(session, file, audio = file.stream(request.audioStreamIndex), subtitle = burned)
        val parameters = common(session, file, request.playSessionId) + request.conversion.parameters + ("subtitles" to if (burned == null) "none" else "burn")
        start(session, parameters)
    }

    suspend fun stop(session: SourceSession, playSessionId: String) {
        plex.send(session, HttpMethod.Get, "$TRANSCODE/stop") { parameter("session", playSessionId) }
    }

    @OptIn(ExperimentalUuidApi::class)
    suspend fun embeddedSubtitles(session: SourceSession, file: StoredFile, subtitle: StreamDto): String {
        val id = Uuid.random().toString()
        try {
            val master = selection.withLock {
                select(session, file, audio = null, subtitle)
                start(session, common(session, file, id) + SUBTITLE_PARAMETERS)
            }
            return segments(session, playlist(session, master.url)).joinToString("\n\n")
        } finally {
            stop(session, id)
        }
    }

    private suspend fun select(session: SourceSession, file: StoredFile, audio: StreamDto?, subtitle: StreamDto?) {
        if (audio == null && subtitle == null) return
        plex.send(session, HttpMethod.Put, "/library/parts/${file.part.id}") {
            parameter("audioStreamID", audio?.id)
            parameter("subtitleStreamID", subtitle?.id)
        }
    }

    private suspend fun start(session: SourceSession, parameters: Map<String, String>): StreamEndpoint {
        plex.send(session, HttpMethod.Get, "$TRANSCODE/decision") { parameters.forEach { (name, value) -> parameter(name, value) } }
        val url = URLBuilder("${session.baseUrl}$TRANSCODE/start.m3u8").apply { parameters.forEach { (name, value) -> this.parameters.append(name, value) } }
        return StreamEndpoint(url.buildString(), emptyMap())
    }

    private suspend fun playlist(session: SourceSession, masterUrl: String): String {
        val master = plex.request(HttpMethod.Get, masterUrl, session.deviceId, token = null).bodyAsText()
        return SUBTITLE_PLAYLIST.find(master)?.groupValues?.get(1) ?: throw AppException(AppError.Unexpected("Plex sent no subtitles."))
    }

    private suspend fun segments(session: SourceSession, playlist: String): List<String> = coroutineScope {
        val names = text(session, playlist).lines().filter { it.isNotBlank() && !it.startsWith('#') }
        val turns = Semaphore(SEGMENTS_AT_ONCE)
        names.map { name -> async { turns.withPermit { text(session, "${playlist.substringBeforeLast('/')}/$name") } } }.awaitAll()
    }

    private suspend fun text(session: SourceSession, path: String): String = plex.send(session, HttpMethod.Get, "$TRANSCODE/$path").bodyAsText()

    private fun common(session: SourceSession, file: StoredFile, sessionId: String) = plex.identity(session.deviceId) + mapOf(
        "path" to "/library/metadata/${file.itemId.value}",
        "mediaIndex" to file.mediaIndex.toString(),
        "partIndex" to "0",
        "protocol" to "hls",
        "fastSeek" to "1",
        "directPlay" to "0",
        "session" to sessionId,
        "transcodeSessionId" to sessionId,
        SESSION_PARAMETER to sessionId,
        TOKEN_PARAMETER to session.accessToken,
        "X-Plex-Client-Profile-Name" to "Generic",
    )

    private val Conversion.parameters: Map<String, String>
        get() = buildMap {
            put("directStream", copiesVideo.toFlag())
            put("directStreamAudio", copiesAudio.toFlag())
            put("X-Plex-Client-Profile-Extra", profile)
            maxBitrate?.let { put("maxVideoBitrate", (it / BITS_PER_KILOBIT).toString()) }
            maxHeight?.let { put("videoResolution", "${it * 16 / 9}x$it") }
        }

    private val Conversion.profile: String
        get() {
            val audio = copiedAudioCodec ?: Conversion.AUDIO_CODEC
            val target = videoTarget(if (copiesVideo) "mp4" else "mpegts", copiedVideoCodec ?: Conversion.VIDEO_CODEC, audio)
            if (copiesAudio) return target
            return "$target+add-limitation(scope=videoAudioCodec&scopeName=$audio&type=upperBound&name=audio.channels&value=$audioChannels&replace=true)"
        }

    private companion object {
        const val TRANSCODE = "/video/:/transcode/universal"
        const val BITS_PER_KILOBIT = 1000
        const val SEGMENTS_AT_ONCE = 6
        const val NOT_FOUND = 404
        val SUBTITLE_PLAYLIST = Regex("""TYPE=SUBTITLES.*URI="([^"]+)"""")
        val SUBTITLE_PARAMETERS = mapOf(
            "directStream" to "1",
            "directStreamAudio" to "1",
            "subtitles" to "segmented",
            "advancedSubtitles" to "text",
            "X-Plex-Client-Profile-Extra" to videoTarget("mp4", "hevc,h264,av1,mpeg2video,vc1", "aac,ac3,eac3,mp3,dca,truehd,flac,opus") +
                "+add-transcode-target(type=subtitleProfile&context=streaming&protocol=hls&container=webvtt&subtitleCodec=webvtt)",
        )

        fun videoTarget(container: String, video: String, audio: String) =
            "add-transcode-target(type=videoProfile&context=streaming&protocol=hls&container=$container&videoCodec=$video&audioCodec=$audio&replace=true)"

        fun Boolean.toFlag() = if (this) "1" else "0"
    }
}
