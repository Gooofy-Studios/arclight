import CoreMedia
import Foundation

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
