import CFFmpeg
import AVFoundation
import UIKit

public struct PlaybackDiagnostics {
    public struct Row: Identifiable {
        public let label: String
        public let value: String
        public var id: String { label }
    }

    var file = ""
    var container = ""
    var video = ""
    var dolbyVisionIn = "none"
    var dolbyVisionOut = "none"
    var videoPath = ""
    var hdrFormat = ""
    var audio = "none"
    var audioPath = ""
    var device = ""
    var converter = ""
    var renderers = ""
    var audioOutput = ""
    var display = ""
    var displayedFrame = ""
    var frameCounters = ""

    public var rows: [Row] {
        [
            Row(label: "File", value: file),
            Row(label: "Container", value: container),
            Row(label: "Video", value: video),
            Row(label: "DV in", value: dolbyVisionIn),
            Row(label: "DV out", value: dolbyVisionOut),
            Row(label: "Path", value: videoPath),
            Row(label: "HDR", value: hdrFormat),
            Row(label: "Audio", value: audio),
            Row(label: "Audio path", value: audioPath),
            Row(label: "Device", value: device),
            Row(label: "P7 conv", value: converter),
            Row(label: "Renderers", value: renderers),
            Row(label: "Output", value: audioOutput),
            Row(label: "Display", value: display),
            Row(label: "Frame", value: displayedFrame),
            Row(label: "Frames", value: frameCounters),
        ].filter { !$0.value.isEmpty }
    }
}

extension PlaybackDiagnostics {
    init(fileName: String, demuxer: Demuxer, plan: VideoPlan, audioFormat: CMAudioFormatDescription?) {
        let stream = demuxer.video
        file = fileName
        container = "\(demuxer.containerName), \(String(format: "%.1f", demuxer.duration)) s"
        video = "\(String(cString: avcodec_get_name(stream.codecID))) \(stream.width)x\(stream.height) @ \(String(format: "%.3f", stream.frameRate))"
        dolbyVisionIn = stream.doviConfig?.summary ?? "none"
        dolbyVisionOut = plan.dolbyVisionOut.map { "\($0.summary) as \($0.atomName) in dvh1" } ?? "none (hvc1)"
        videoPath = Self.describe(plan.path)
        hdrFormat = Self.hdrFormat(stream, plan: plan)
        audio = demuxer.audio.map(Self.describe) ?? "none"
        audioPath = Self.audioPath(demuxer.audio, format: audioFormat)
        device = Self.deviceCapabilities()
    }

    mutating func updateLive(converterStats: ProfileSevenConverter.Stats?, videoRenderer: AVSampleBufferVideoRenderer,
                             audioRenderer: AVSampleBufferAudioRenderer, screen: UIScreen) {
        if let stats = converterStats {
            converter = "AUs \(stats.accessUnits), RPUs \(stats.rpusConverted), RPU errors \(stats.rpuFailures), EL NALs dropped \(stats.enhancementNalsDropped)"
                + (stats.lastError.map { " — \($0)" } ?? "")
        }
        audioOutput = Self.audioOutput()
        renderers = "video \(Self.describe(videoRenderer.status, videoRenderer.error)), audio \(Self.describe(audioRenderer.status, audioRenderer.error))"
        display = String(format: "EDR headroom %.2f (potential %.2f)", screen.currentEDRHeadroom, screen.potentialEDRHeadroom)
        if #available(iOS 18.0, *), let buffer = videoRenderer.displayedPixelBuffer() {
            displayedFrame = Self.describe(buffer)
        }
    }

    private static func describe(_ path: VideoPlan.Path) -> String {
        switch path {
        case .dolbyVisionPassthrough: "DV passthrough"
        case .profileSevenToEightOne: "P7 → P8.1 (libdovi mode 2, EL dropped)"
        case .baseLayer(let reason): "HDR10 base layer: \(reason)"
        case .plainHEVC: "HEVC (no DV)"
        }
    }

    private static func hdrFormat(_ stream: VideoStreamInfo, plan: VideoPlan) -> String {
        let transfer = String(cString: av_color_transfer_name(stream.colorTransfer))
        let primaries = String(cString: av_color_primaries_name(stream.colorPrimaries))
        let signal = plan.dolbyVisionOut != nil ? "Dolby Vision" : stream.colorTransfer == AVCOL_TRC_SMPTE2084 ? "HDR10" : stream.colorTransfer == AVCOL_TRC_ARIB_STD_B67 ? "HLG" : "SDR"
        let mastering = stream.masteringDisplay != nil ? ", mdcv" : ""
        let light = stream.contentLight.map { ", MaxCLL \($0.MaxCLL)/FALL \($0.MaxFALL)" } ?? ""
        return "\(signal) (\(transfer), \(primaries)\(mastering)\(light))"
    }

    private static func describe(_ audio: AudioStreamInfo) -> String {
        let atmos = audio.codecID == AV_CODEC_ID_EAC3 && audio.profile == AV_PROFILE_EAC3_DDP_ATMOS ? " JOC (Atmos)" : ""
        return "\(audio.codecName)\(atmos) \(audio.channels)ch \(audio.sampleRate) Hz"
    }

    private static func audioPath(_ audio: AudioStreamInfo?, format: CMAudioFormatDescription?) -> String {
        guard let audio else { return "" }
        guard format != nil else { return "unsupported in spike (\(audio.codecName)), video only" }
        return "compressed → AVSampleBufferAudioRenderer"
    }

    private static func audioOutput() -> String {
        let session = AVAudioSession.sharedInstance()
        let ports = session.currentRoute.outputs.map { "\($0.portName) (spatial \($0.isSpatialAudioEnabled ? "on" : "off"))" }
        return "\(ports.joined(separator: ", ")), max \(session.maximumOutputNumberOfChannels)ch"
    }

    private static func deviceCapabilities() -> String {
        let dolbyVision = VideoPlanner.deviceDecodesDolbyVision ? "yes" : "no"
        let hdr = AVPlayer.eligibleForHDRPlayback ? "yes" : "no"
        return "DV HW decode \(dolbyVision), HDR eligible \(hdr)"
    }

    private static func describe(_ status: AVQueuedSampleBufferRenderingStatus, _ error: Error?) -> String {
        switch status {
        case .rendering: "rendering"
        case .failed: "FAILED \(error?.localizedDescription ?? "")"
        default: "idle"
        }
    }

    private static func describe(_ buffer: CVPixelBuffer) -> String {
        let format = CVPixelBufferGetPixelFormatType(buffer)
        let fourCC = String(bytes: bigEndian(Int(format), size: 4), encoding: .ascii) ?? "\(format)"
        let attachments = CVBufferCopyAttachments(buffer, .shouldPropagate) as? [String: Any] ?? [:]
        let transfer = attachments[kCVImageBufferTransferFunctionKey as String].map { "\($0)" } ?? "-"
        let keys = attachments.keys.sorted().joined(separator: ", ")
        return "\(fourCC) \(CVPixelBufferGetWidth(buffer))x\(CVPixelBufferGetHeight(buffer)), transfer \(transfer); keys: \(keys)"
    }
}
