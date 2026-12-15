import CFFmpeg
import CoreGraphics
import CoreMedia

final class ImageSubtitleDecoder {
    private static let timeBase = AVRational(num: 1, den: 1_000_000)
    private static let openEnded = UInt32.max

    private var context: UnsafeMutablePointer<AVCodecContext>?
    private var packet = av_packet_alloc()
    private let fallbackCanvas: CGSize

    static func make(for demuxer: Demuxer) -> ImageSubtitleDecoder? {
        demuxer.subtitleParameters.flatMap {
            ImageSubtitleDecoder(parameters: $0, fallbackCanvas: CGSize(width: Int(demuxer.video.width), height: Int(demuxer.video.height)))
        }
    }

    init?(parameters: UnsafePointer<AVCodecParameters>, fallbackCanvas: CGSize) {
        self.fallbackCanvas = fallbackCanvas
        guard let codec = avcodec_find_decoder(parameters.pointee.codec_id) else { return nil }
        context = avcodec_alloc_context3(codec)
        guard let context, avcodec_parameters_to_context(context, parameters) >= 0 else { return nil }
        context.pointee.pkt_timebase = Self.timeBase
        guard avcodec_open2(context, codec, nil) >= 0 else { return nil }
    }

    deinit {
        avcodec_free_context(&context)
        av_packet_free(&packet)
    }

    func decode(_ media: MediaPacket) -> ImageSubtitle? {
        guard let context, let packet, media.pts.isValid, av_new_packet(packet, Int32(media.data.count)) >= 0 else { return nil }
        defer { av_packet_unref(packet) }
        media.data.withUnsafeBytes { bytes in
            _ = memcpy(packet.pointee.data, bytes.baseAddress!, bytes.count)
        }
        packet.pointee.pts = CMTimeConvertScale(media.pts, timescale: Self.timeBase.den, method: .roundHalfAwayFromZero).value
        var subtitle = AVSubtitle()
        var gotSubtitle: Int32 = 0
        guard avcodec_decode_subtitle2(context, &subtitle, &gotSubtitle, packet) >= 0, gotSubtitle != 0 else { return nil }
        defer { avsubtitle_free(&subtitle) }
        return imageSubtitle(from: subtitle, at: media.pts.seconds)
    }

    func flush() {
        guard let context else { return }
        avcodec_flush_buffers(context)
    }

    private func imageSubtitle(from subtitle: AVSubtitle, at seconds: Double) -> ImageSubtitle {
        let hasEnd = subtitle.end_display_time > subtitle.start_display_time && subtitle.end_display_time != Self.openEnded
        return ImageSubtitle(
            start: seconds + Double(subtitle.start_display_time) / 1000,
            end: hasEnd ? seconds + Double(subtitle.end_display_time) / 1000 : nil,
            canvas: canvas,
            bitmaps: (0..<Int(subtitle.num_rects)).compactMap { subtitle.rects[$0].flatMap(SubtitleBitmap.make) }
        )
    }

    private var canvas: CGSize {
        guard let context, context.pointee.width > 0, context.pointee.height > 0 else { return fallbackCanvas }
        return CGSize(width: Int(context.pointee.width), height: Int(context.pointee.height))
    }
}
