package studio.gooofy.arclight.android.player

import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

class DolbyVisionCodecSelector(private val decodesDolbyVision: Boolean) : MediaCodecSelector {
    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean,
    ): List<MediaCodecInfo> {
        val decoderMime = if (mimeType == MimeTypes.VIDEO_DOLBY_VISION && !decodesDolbyVision) MimeTypes.VIDEO_H265 else mimeType
        return MediaCodecSelector.DEFAULT.getDecoderInfos(decoderMime, requiresSecureDecoder, requiresTunnelingDecoder)
    }
}
