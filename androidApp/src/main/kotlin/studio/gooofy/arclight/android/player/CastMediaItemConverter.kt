package studio.gooofy.arclight.android.player

import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.common.MediaItem
import com.google.android.gms.cast.HlsSegmentFormat
import com.google.android.gms.cast.HlsVideoSegmentFormat
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaQueueItem
import studio.gooofy.arclight.core.player.PlaybackStream

class CastMediaItemConverter(private val stream: PlaybackStream) : MediaItemConverter {
    private val fallback = DefaultMediaItemConverter()

    override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem = fallback.toMediaItem(mediaQueueItem)

    override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
        val queueItem = fallback.toMediaQueueItem(mediaItem)
        val media = queueItem.media ?: return queueItem
        return if (stream.copiesVideo) MediaQueueItem.Builder(media.withMp4Segments()).build() else queueItem
    }

    private fun MediaInfo.withMp4Segments(): MediaInfo = MediaInfo.Builder(stream.endpoint.url)
        .setContentUrl(stream.endpoint.url)
        .setContentType(contentType)
        .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
        .setMetadata(metadata)
        .setCustomData(customData)
        .setHlsSegmentFormat(HlsSegmentFormat.FMP4)
        .setHlsVideoSegmentFormat(HlsVideoSegmentFormat.FMP4)
        .build()
}
