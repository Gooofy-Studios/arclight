import CFFmpeg
import CoreMedia
import VideoToolbox

struct VideoPlan {
    enum Path {
        case dolbyVisionPassthrough
        case profileSevenToEightOne
        case baseLayer(reason: String)
        case plainHEVC
        case plainH264
    }

    let path: Path
    let formatDescription: CMVideoFormatDescription
    let converter: ProfileSevenConverter?
    let dolbyVisionOut: DolbyVisionConfig?
}

enum VideoPlanError: LocalizedError {
    case unsupportedCodec(String)
    case missingHvcC
    case missingAvcC
    case formatDescription(OSStatus)

    var errorDescription: String? {
        switch self {
        case .unsupportedCodec(let name): "Only HEVC and H.264 are supported, got \(name)"
        case .missingHvcC: "No hvcC in extradata (Annex B input is out of scope)"
        case .missingAvcC: "No avcC in extradata (Annex B input is out of scope)"
        case .formatDescription(let status): "CMVideoFormatDescriptionCreate failed (\(status))"
        }
    }
}

enum VideoPlanner {
    static var deviceDecodesDolbyVision: Bool {
        VTIsHardwareDecodeSupported(kCMVideoCodecType_DolbyVisionHEVC)
    }

    static func plan(for stream: VideoStreamInfo, forcedBaseLayerReason: String?) throws -> VideoPlan {
        if stream.codecID == AV_CODEC_ID_H264 { return try h264Plan(stream) }
        guard stream.codecID == AV_CODEC_ID_HEVC else {
            throw VideoPlanError.unsupportedCodec(String(cString: avcodec_get_name(stream.codecID)))
        }
        guard HEVCConfigurationRecord.isValid(stream.extradata) else { throw VideoPlanError.missingHvcC }
        guard let source = stream.doviConfig else {
            return try basePlan(stream, path: .plainHEVC, dropsEnhancementLayer: false)
        }

        let isProfileSeven = source.profile == 7
        if let reason = forcedBaseLayerReason ?? missingDecoderReason ?? missingDataReason(stream) {
            return try basePlan(stream, path: .baseLayer(reason: reason), dropsEnhancementLayer: isProfileSeven)
        }

        let plan = try dolbyVisionPlan(stream, source: source, convertsProfileSeven: isProfileSeven)
        guard formatIsDecodable(plan.formatDescription) else {
            return try basePlan(stream, path: .baseLayer(reason: "VideoToolbox rejected the DV format"), dropsEnhancementLayer: isProfileSeven)
        }
        return plan
    }

    private static func h264Plan(_ stream: VideoStreamInfo) throws -> VideoPlan {
        guard stream.extradata.first == 1 else { throw VideoPlanError.missingAvcC }
        return VideoPlan(
            path: .plainH264,
            formatDescription: try FormatDescriptions.video(stream, codecType: kCMVideoCodecType_H264, atoms: ["avcC": stream.extradata]),
            converter: nil,
            dolbyVisionOut: nil
        )
    }

    private static var missingDecoderReason: String? {
        deviceDecodesDolbyVision ? nil : "no DV hardware decoder"
    }

    private static func missingDataReason(_ stream: VideoStreamInfo) -> String? {
        stream.hasDolbyVisionData ? nil : "file is labeled DV but has no DV data"
    }

    private static func dolbyVisionPlan(_ stream: VideoStreamInfo, source: DolbyVisionConfig, convertsProfileSeven: Bool) throws -> VideoPlan {
        let output = convertsProfileSeven ? source.convertedToProfile81 : source
        let hvcC = convertsProfileSeven ? HEVCConfigurationRecord.removingEnhancementLayer(stream.extradata) : stream.extradata
        let atoms = ["hvcC": hvcC, output.atomName: output.atomPayload]
        return VideoPlan(
            path: convertsProfileSeven ? .profileSevenToEightOne : .dolbyVisionPassthrough,
            formatDescription: try FormatDescriptions.video(stream, codecType: kCMVideoCodecType_DolbyVisionHEVC, atoms: atoms),
            converter: convertsProfileSeven ? converter(hvcC, rewritesRPU: true) : nil,
            dolbyVisionOut: output
        )
    }

    private static func basePlan(_ stream: VideoStreamInfo, path: VideoPlan.Path, dropsEnhancementLayer: Bool) throws -> VideoPlan {
        let hvcC = dropsEnhancementLayer ? HEVCConfigurationRecord.removingEnhancementLayer(stream.extradata) : stream.extradata
        return VideoPlan(
            path: path,
            formatDescription: try FormatDescriptions.video(stream, codecType: kCMVideoCodecType_HEVC, atoms: ["hvcC": hvcC]),
            converter: dropsEnhancementLayer ? converter(hvcC, rewritesRPU: false) : nil,
            dolbyVisionOut: nil
        )
    }

    private static func converter(_ hvcC: Data, rewritesRPU: Bool) -> ProfileSevenConverter {
        ProfileSevenConverter(nalLengthSize: HEVCConfigurationRecord.nalLengthSize(hvcC), rewritesRPU: rewritesRPU)
    }

    private static func formatIsDecodable(_ format: CMVideoFormatDescription) -> Bool {
        var session: VTDecompressionSession?
        let status = VTDecompressionSessionCreate(
            allocator: nil, formatDescription: format, decoderSpecification: nil,
            imageBufferAttributes: nil, outputCallback: nil, decompressionSessionOut: &session
        )
        if let session { VTDecompressionSessionInvalidate(session) }
        return status == noErr
    }
}
