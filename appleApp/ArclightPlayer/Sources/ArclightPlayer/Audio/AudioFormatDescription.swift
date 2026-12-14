import CFFmpeg
import AudioToolbox
import CoreMedia

enum AudioFormatDescription {
    static func passthrough(_ stream: AudioStreamInfo) -> CMAudioFormatDescription? {
        guard let formatID = passthroughFormatID(stream.codecID) else { return nil }
        var description = AudioStreamBasicDescription(
            mSampleRate: Float64(stream.sampleRate), mFormatID: formatID, mFormatFlags: 0,
            mBytesPerPacket: 0, mFramesPerPacket: 1536,
            mBytesPerFrame: 0, mChannelsPerFrame: UInt32(stream.channels), mBitsPerChannel: 0, mReserved: 0
        )
        return make(&description, layout: nil)
    }

    static func pcm(sampleRate: Int32, channels: Int32, channelMask: UInt64) -> CMAudioFormatDescription? {
        let bytesPerFrame = UInt32(MemoryLayout<Float>.size) * UInt32(channels)
        var description = AudioStreamBasicDescription(
            mSampleRate: Float64(sampleRate), mFormatID: kAudioFormatLinearPCM,
            mFormatFlags: kAudioFormatFlagIsFloat | kAudioFormatFlagIsPacked,
            mBytesPerPacket: bytesPerFrame, mFramesPerPacket: 1,
            mBytesPerFrame: bytesPerFrame, mChannelsPerFrame: UInt32(channels), mBitsPerChannel: 32, mReserved: 0
        )
        var layout = AudioChannelLayout()
        layout.mChannelLayoutTag = kAudioChannelLayoutTag_UseChannelBitmap
        layout.mChannelBitmap = AudioChannelBitmap(rawValue: UInt32(truncatingIfNeeded: channelMask))
        return make(&description, layout: &layout)
    }

    private static func passthroughFormatID(_ codecID: AVCodecID) -> AudioFormatID? {
        switch codecID {
        case AV_CODEC_ID_EAC3: kAudioFormatEnhancedAC3
        case AV_CODEC_ID_AC3: kAudioFormatAC3
        default: nil
        }
    }

    private static func make(_ description: inout AudioStreamBasicDescription, layout: UnsafePointer<AudioChannelLayout>?) -> CMAudioFormatDescription? {
        var format: CMAudioFormatDescription?
        let status = CMAudioFormatDescriptionCreate(
            allocator: nil, asbd: &description,
            layoutSize: layout == nil ? 0 : MemoryLayout<AudioChannelLayout>.size, layout: layout,
            magicCookieSize: 0, magicCookie: nil, extensions: nil, formatDescriptionOut: &format
        )
        return status == noErr ? format : nil
    }
}
