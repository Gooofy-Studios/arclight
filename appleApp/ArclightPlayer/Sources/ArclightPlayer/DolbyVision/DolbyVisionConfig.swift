import CFFmpeg
import Foundation

struct DolbyVisionConfig: Equatable {
    var versionMajor: UInt8 = 1
    var versionMinor: UInt8 = 0
    var profile: UInt8
    var level: UInt8
    var rpuPresent: Bool
    var elPresent: Bool
    var blPresent: Bool
    var blCompatibilityID: UInt8

    init(_ record: AVDOVIDecoderConfigurationRecord) {
        versionMajor = record.dv_version_major
        versionMinor = record.dv_version_minor
        profile = record.dv_profile
        level = record.dv_level
        rpuPresent = record.rpu_present_flag != 0
        elPresent = record.el_present_flag != 0
        blPresent = record.bl_present_flag != 0
        blCompatibilityID = record.dv_bl_signal_compatibility_id
    }

    var convertedToProfile81: DolbyVisionConfig {
        var config = self
        config.profile = 8
        config.rpuPresent = true
        config.elPresent = false
        config.blPresent = true
        config.blCompatibilityID = 1
        return config
    }

    var atomName: String { profile > 7 ? "dvvC" : "dvcC" }

    var summary: String {
        let layers = [blPresent ? "BL" : nil, elPresent ? "EL" : nil, rpuPresent ? "RPU" : nil].compactMap { $0 }
        return "P\(profile).\(String(format: "%02d", level)) \(layers.joined(separator: "+")) compat \(blCompatibilityID)"
    }

    var atomPayload: Data {
        let flags = UInt16(profile & 0x7F) << 9
            | UInt16(level & 0x3F) << 3
            | (rpuPresent ? 1 << 2 : 0)
            | (elPresent ? 1 << 1 : 0)
            | (blPresent ? 1 : 0)
        var bytes = [UInt8](repeating: 0, count: 24)
        bytes[0] = versionMajor
        bytes[1] = versionMinor
        bytes[2] = UInt8(flags >> 8)
        bytes[3] = UInt8(flags & 0xFF)
        bytes[4] = blCompatibilityID << 4
        return Data(bytes)
    }
}
