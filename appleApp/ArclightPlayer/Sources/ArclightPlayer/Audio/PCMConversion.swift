import CFFmpeg
import Foundation

struct PCMFormatKey: Equatable {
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

enum PCMInterleaver {
    static func floats(from frame: UnsafeMutablePointer<AVFrame>, gain: Float) -> Data? {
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
        if gain != 1 { output = output.map { VolumeBoost.limited($0, gain: gain) } }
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
