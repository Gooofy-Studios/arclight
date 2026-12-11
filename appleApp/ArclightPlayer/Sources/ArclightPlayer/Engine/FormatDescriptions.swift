import CFFmpeg
import AudioToolbox
import CoreMedia

enum FormatDescriptions {
    static func video(_ stream: VideoStreamInfo, codecType: CMVideoCodecType, atoms: [String: Data]) throws -> CMVideoFormatDescription {
        var extensions: [CFString: Any] = [
            kCMFormatDescriptionExtension_SampleDescriptionExtensionAtoms: atoms,
            kCMFormatDescriptionExtension_FullRangeVideo: stream.colorRange == AVCOL_RANGE_JPEG,
        ]
        extensions.merge(colorExtensions(stream)) { $1 }
        if let mastering = stream.masteringDisplay, mastering.has_primaries != 0, mastering.has_luminance != 0 {
            extensions[kCMFormatDescriptionExtension_MasteringDisplayColorVolume] = masteringDisplayPayload(mastering)
        }
        if let light = stream.contentLight {
            extensions[kCMFormatDescriptionExtension_ContentLightLevelInfo] = Data(bigEndian(Int(light.MaxCLL), size: 2) + bigEndian(Int(light.MaxFALL), size: 2))
        }

        var format: CMVideoFormatDescription?
        let status = CMVideoFormatDescriptionCreate(
            allocator: nil, codecType: codecType, width: stream.width, height: stream.height,
            extensions: extensions as CFDictionary, formatDescriptionOut: &format
        )
        guard status == noErr, let format else { throw VideoPlanError.formatDescription(status) }
        return format
    }

    static func passthroughAudio(_ stream: AudioStreamInfo) -> CMAudioFormatDescription? {
        guard let formatID = passthroughFormatID(stream.codecID) else { return nil }
        var description = AudioStreamBasicDescription(
            mSampleRate: Float64(stream.sampleRate), mFormatID: formatID, mFormatFlags: 0,
            mBytesPerPacket: 0, mFramesPerPacket: 1536,
            mBytesPerFrame: 0, mChannelsPerFrame: UInt32(stream.channels), mBitsPerChannel: 0, mReserved: 0
        )
        return audioFormat(&description, layout: nil)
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
        return audioFormat(&description, layout: &layout)
    }

    private static func passthroughFormatID(_ codecID: AVCodecID) -> AudioFormatID? {
        switch codecID {
        case AV_CODEC_ID_EAC3: kAudioFormatEnhancedAC3
        case AV_CODEC_ID_AC3: kAudioFormatAC3
        default: nil
        }
    }

    private static func audioFormat(_ description: inout AudioStreamBasicDescription, layout: UnsafePointer<AudioChannelLayout>?) -> CMAudioFormatDescription? {
        var format: CMAudioFormatDescription?
        let status = CMAudioFormatDescriptionCreate(
            allocator: nil, asbd: &description,
            layoutSize: layout == nil ? 0 : MemoryLayout<AudioChannelLayout>.size, layout: layout,
            magicCookieSize: 0, magicCookie: nil, extensions: nil, formatDescriptionOut: &format
        )
        return status == noErr ? format : nil
    }

    private static func colorExtensions(_ stream: VideoStreamInfo) -> [CFString: Any] {
        var extensions: [CFString: Any] = [:]
        if stream.colorPrimaries == AVCOL_PRI_BT2020 {
            extensions[kCMFormatDescriptionExtension_ColorPrimaries] = kCMFormatDescriptionColorPrimaries_ITU_R_2020
        }
        if stream.colorSpace == AVCOL_SPC_BT2020_NCL {
            extensions[kCMFormatDescriptionExtension_YCbCrMatrix] = kCMFormatDescriptionYCbCrMatrix_ITU_R_2020
        }
        switch stream.colorTransfer {
        case AVCOL_TRC_SMPTE2084:
            extensions[kCMFormatDescriptionExtension_TransferFunction] = kCMFormatDescriptionTransferFunction_SMPTE_ST_2084_PQ
        case AVCOL_TRC_ARIB_STD_B67:
            extensions[kCMFormatDescriptionExtension_TransferFunction] = kCMFormatDescriptionTransferFunction_ITU_R_2100_HLG
        default:
            break
        }
        return extensions
    }

    private static func masteringDisplayPayload(_ metadata: AVMasteringDisplayMetadata) -> Data {
        let primaries = metadata.display_primaries
        let greenBlueRed = [primaries.1, primaries.2, primaries.0]
        var bytes: [UInt8] = []
        for primary in greenBlueRed {
            bytes += chromaticity(primary.0) + chromaticity(primary.1)
        }
        bytes += chromaticity(metadata.white_point.0) + chromaticity(metadata.white_point.1)
        bytes += bigEndian(Int(av_q2d(metadata.max_luminance) * 10_000), size: 4)
        bytes += bigEndian(Int(av_q2d(metadata.min_luminance) * 10_000), size: 4)
        return Data(bytes)
    }

    private static func chromaticity(_ value: AVRational) -> [UInt8] {
        bigEndian(Int(av_q2d(value) * 50_000), size: 2)
    }
}
