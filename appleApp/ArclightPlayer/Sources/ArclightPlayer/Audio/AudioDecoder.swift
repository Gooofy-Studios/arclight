import CFFmpeg
import CoreMedia

final class AudioDecoder {
    private static let timeBase = AVRational(num: 1, den: 1_000_000)
    private static let maxTimestampDrift = CMTime(value: 1, timescale: 10)

    let codecName: String
    private let boost: VolumeBoost
    private var context: UnsafeMutablePointer<AVCodecContext>?
    private var frame = av_frame_alloc()
    private var packet = av_packet_alloc()
    private var format: CMAudioFormatDescription?
    private var formatKey: PCMFormatKey?
    private var nextPTS: CMTime?

    init?(parameters: UnsafePointer<AVCodecParameters>, boost: VolumeBoost) {
        self.boost = boost
        codecName = String(cString: avcodec_get_name(parameters.pointee.codec_id))
        guard let codec = avcodec_find_decoder(parameters.pointee.codec_id) else { return nil }
        context = avcodec_alloc_context3(codec)
        guard let context, avcodec_parameters_to_context(context, parameters) >= 0 else { return nil }
        context.pointee.pkt_timebase = Self.timeBase
        guard avcodec_open2(context, codec, nil) >= 0 else { return nil }
    }

    deinit {
        avcodec_free_context(&context)
        av_frame_free(&frame)
        av_packet_free(&packet)
    }

    func decode(_ media: MediaPacket) -> [CMSampleBuffer] {
        guard let context, let packet, let frame, send(media, packet: packet, to: context) else { return [] }
        var buffers: [CMSampleBuffer] = []
        while avcodec_receive_frame(context, frame) >= 0 {
            defer { av_frame_unref(frame) }
            if let buffer = sampleBuffer(from: frame) { buffers.append(buffer) }
        }
        return buffers
    }

    func flush() {
        nextPTS = nil
        guard let context else { return }
        avcodec_flush_buffers(context)
    }

    private func send(_ media: MediaPacket, packet: UnsafeMutablePointer<AVPacket>, to context: UnsafeMutablePointer<AVCodecContext>) -> Bool {
        guard av_new_packet(packet, Int32(media.data.count)) >= 0 else { return false }
        defer { av_packet_unref(packet) }
        media.data.withUnsafeBytes { bytes in
            _ = memcpy(packet.pointee.data, bytes.baseAddress!, bytes.count)
        }
        packet.pointee.pts = Self.ticks(media.pts)
        return avcodec_send_packet(context, packet) >= 0
    }

    private func sampleBuffer(from frame: UnsafeMutablePointer<AVFrame>) -> CMSampleBuffer? {
        guard let samples = PCMInterleaver.floats(from: frame, gain: boost.gain), let format = pcmFormat(for: frame) else { return nil }
        let pts = continuousPTS(for: frame)
        return SampleBufferFactory.pcm(samples, frames: Int(frame.pointee.nb_samples), pts: pts, format: format)
    }

    private func continuousPTS(for frame: UnsafeMutablePointer<AVFrame>) -> CMTime {
        let timestamp = frame.pointee.best_effort_timestamp
        let reported = timestamp == Int64.min ? CMTime.invalid : CMTime(value: timestamp, timescale: Self.timeBase.den)
        let pts = Self.isContinuous(reported, expected: nextPTS) ? nextPTS! : CMTimeConvertScale(reported, timescale: frame.pointee.sample_rate, method: .roundHalfAwayFromZero)
        nextPTS = pts.isValid ? pts + CMTime(value: Int64(frame.pointee.nb_samples), timescale: frame.pointee.sample_rate) : nil
        return pts
    }

    private static func isContinuous(_ reported: CMTime, expected: CMTime?) -> Bool {
        guard let expected, expected.isValid else { return false }
        return !reported.isValid || CMTimeAbsoluteValue(reported - expected) < maxTimestampDrift
    }

    private func pcmFormat(for frame: UnsafeMutablePointer<AVFrame>) -> CMAudioFormatDescription? {
        let key = PCMFormatKey(frame)
        if key != formatKey {
            format = AudioFormatDescription.pcm(sampleRate: key.sampleRate, channels: key.channels, channelMask: key.channelMask)
            formatKey = key
        }
        return format
    }

    private static func ticks(_ time: CMTime) -> Int64 {
        guard time.isValid else { return Int64.min }
        return CMTimeConvertScale(time, timescale: timeBase.den, method: .roundHalfAwayFromZero).value
    }
}
