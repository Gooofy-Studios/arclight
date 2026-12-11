import CFFmpeg
import CoreMedia

final class AudioDecoder {
    private static let timeBase = AVRational(num: 1, den: 1_000_000)
    private static let maxTimestampDrift = CMTime(value: 1, timescale: 10)

    let codecName: String
    private var context: UnsafeMutablePointer<AVCodecContext>?
    private var frame = av_frame_alloc()
    private var packet = av_packet_alloc()
    private var format: CMAudioFormatDescription?
    private var formatKey: PCMFormatKey?
    private var nextPTS: CMTime?

    init?(parameters: UnsafePointer<AVCodecParameters>) {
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
        guard let samples = PCMInterleaver.floats(from: frame), let format = pcmFormat(for: frame) else { return nil }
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
            format = FormatDescriptions.pcm(sampleRate: key.sampleRate, channels: key.channels, channelMask: key.channelMask)
            formatKey = key
        }
        return format
    }

    private static func ticks(_ time: CMTime) -> Int64 {
        guard time.isValid else { return Int64.min }
        return CMTimeConvertScale(time, timescale: timeBase.den, method: .roundHalfAwayFromZero).value
    }
}

private struct PCMFormatKey: Equatable {
    let sampleRate: Int32
    let channels: Int32
    let channelMask: UInt64

    init(_ frame: UnsafeMutablePointer<AVFrame>) {
        sampleRate = frame.pointee.sample_rate
        channels = frame.pointee.ch_layout.nb_channels
        channelMask = Self.mask(frame.pointee.ch_layout)
    }

    private static func mask(_ layout: AVChannelLayout) -> UInt64 {
        if layout.order == AV_CHANNEL_ORDER_NATIVE { return layout.u.mask }
        var fallback = AVChannelLayout()
        av_channel_layout_default(&fallback, layout.nb_channels)
        return fallback.u.mask
    }
}

private enum PCMInterleaver {
    static func floats(from frame: UnsafeMutablePointer<AVFrame>) -> Data? {
        let format = AVSampleFormat(rawValue: frame.pointee.format)
        guard let sample = reader(for: av_get_packed_sample_fmt(format)) else { return nil }
        let channels = Int(frame.pointee.ch_layout.nb_channels)
        let count = Int(frame.pointee.nb_samples)
        let isPlanar = av_sample_fmt_is_planar(format) != 0
        var output = [Float](repeating: 0, count: channels * count)
        for channel in 0..<channels {
            let plane = UnsafeRawPointer(frame.pointee.extended_data[isPlanar ? channel : 0]!)
            for index in 0..<count {
                output[index * channels + channel] = sample(plane, isPlanar ? index : index * channels + channel)
            }
        }
        return output.withUnsafeBufferPointer { Data(buffer: $0) }
    }

    private static func reader(for format: AVSampleFormat) -> ((UnsafeRawPointer, Int) -> Float)? {
        switch format {
        case AV_SAMPLE_FMT_FLT: { $0.load(fromByteOffset: $1 * 4, as: Float.self) }
        case AV_SAMPLE_FMT_S16: { Float($0.load(fromByteOffset: $1 * 2, as: Int16.self)) / 32_768 }
        case AV_SAMPLE_FMT_S32: { Float($0.load(fromByteOffset: $1 * 4, as: Int32.self)) / 2_147_483_648 }
        default: nil
        }
    }
}
