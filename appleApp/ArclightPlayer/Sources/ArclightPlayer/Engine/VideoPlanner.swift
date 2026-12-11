import CFFmpeg
import CoreMedia
import VideoToolbox

struct VideoPlan {
    enum Path {
        case dolbyVisionPassthrough
        case profileSevenToEightOne
        case baseLayer(reason: String)
        case plainHEVC
    }

    let path: Path
    let formatDescription: CMVideoFormatDescription
    let converter: ProfileSevenConverter?
    let dolbyVisionOut: DolbyVisionConfig?
}

enum VideoPlanError: LocalizedError {
    case unsupportedCodec(String)
    case missingHvcC
    case formatDescription(OSStatus)

    var errorDescription: String? {
        switch self {
        case .unsupportedCodec(let name): "Spike only handles HEVC, got \(name)"
        case .missingHvcC: "No hvcC in extradata (Annex B input is out of scope)"
        case .formatDescription(let status): "CMVideoFormatDescriptionCreate failed (\(status))"
        }
    }
}

enum VideoPlanner {
    static var deviceDecodesDolbyVision: Bool {
        VTIsHardwareDecodeSupported(kCMVideoCodecType_DolbyVisionHEVC)
    }

    static func plan(for stream: VideoStreamInfo, forcedBaseLayerReason: String?) throws -> VideoPlan {
        guard stream.codecID == AV_CODEC_ID_HEVC else {
            throw VideoPlanError.unsupportedCodec(String(cString: avcodec_get_name(stream.codecID)))
        }
        guard HEVCConfigurationRecord.isValid(stream.extradata) else { throw VideoPlanError.missingHvcC }
        guard let source = stream.doviConfig else {
            return try basePlan(stream, path: .plainHEVC, dropsEnhancementLayer: false)
        }

        let isProfileSeven = source.profile == 7
        if let reason = forcedBaseLayerReason ?? missingDecoderReason {
            return try basePlan(stream, path: .baseLayer(reason: reason), dropsEnhancementLayer: isProfileSeven)
        }

        let plan = try dolbyVisionPlan(stream, source: source, convertsProfileSeven: isProfileSeven)
        guard formatIsDecodable(plan.formatDescription) else {
            return try basePlan(stream, path: .baseLayer(reason: "VideoToolbox rejected the DV format"), dropsEnhancementLayer: isProfileSeven)
        }
        return plan
    }

    private static var missingDecoderReason: String? {
        deviceDecodesDolbyVision ? nil : "no DV hardware decoder"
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
