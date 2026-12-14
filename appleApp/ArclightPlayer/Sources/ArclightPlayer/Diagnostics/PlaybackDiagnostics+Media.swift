import CFFmpeg
import Foundation

extension PlaybackDiagnostics {
    init(fileName: String, media: PreparedMedia) {
        let demuxer = media.demuxer
        let plan = media.videoPlan
        let stream = demuxer.video
        file = fileName
        container = "\(demuxer.containerName), \(String(format: "%.1f", demuxer.duration)) s"
        video = "\(String(cString: avcodec_get_name(stream.codecID))) \(stream.profile) \(stream.width)x\(stream.height) @ \(String(format: "%.3f", stream.frameRate))"
        dolbyVisionIn = stream.doviConfig?.summary ?? "none"
        let sampleEntry = stream.codecID == AV_CODEC_ID_H264 ? "avc1" : "hvc1"
        dolbyVisionOut = plan.dolbyVisionOut.map { "\($0.summary) as \($0.atomName) in dvh1" } ?? "none (\(sampleEntry))"
        videoPath = Self.describe(plan.path)
        hdrFormat = Self.hdrFormat(stream, plan: plan)
        audio = demuxer.audio.map(Self.describe) ?? "none"
        audioPath = Self.audioPath(demuxer.audio, plan: media.audioPlan)
    }

    mutating func update(network: NetworkStats?) {
        self.network = network.map(Self.describe) ?? ""
    }

    mutating func update(frames: FrameCounts) {
        frameCounters = "total \(frames.total), dropped \(frames.dropped), corrupted \(frames.corrupted), delay \(String(format: "%.3f", frames.delay)) s"
    }

    private static func describe(_ path: VideoPlan.Path) -> String {
        switch path {
        case .dolbyVisionPassthrough: "DV passthrough"
        case .profileSevenToEightOne: "P7 → P8.1 (libdovi mode 2, EL dropped)"
        case .baseLayer(let reason): "HDR10 base layer: \(reason)"
        case .plainHEVC: "HEVC (no DV)"
        case .plainH264: "H.264"
        }
    }

    private static func hdrFormat(_ stream: VideoStreamInfo, plan: VideoPlan) -> String {
        let transfer = String(cString: av_color_transfer_name(stream.colorTransfer))
        let primaries = String(cString: av_color_primaries_name(stream.colorPrimaries))
        let mastering = stream.masteringDisplay != nil ? ", mdcv" : ""
        let light = stream.contentLight.map { ", MaxCLL \($0.MaxCLL)/FALL \($0.MaxFALL)" } ?? ""
        return "\(signal(stream, plan: plan)) (\(transfer), \(primaries)\(mastering)\(light))"
    }

    private static func signal(_ stream: VideoStreamInfo, plan: VideoPlan) -> String {
        if plan.dolbyVisionOut != nil { return "Dolby Vision" }
        switch stream.colorTransfer {
        case AVCOL_TRC_SMPTE2084: return "HDR10"
        case AVCOL_TRC_ARIB_STD_B67: return "HLG"
        default: return "SDR"
        }
    }

    private static func describe(_ audio: AudioStreamInfo) -> String {
        let atmos = audio.codecID == AV_CODEC_ID_EAC3 && audio.profile == AV_PROFILE_EAC3_DDP_ATMOS ? " JOC (Atmos)" : ""
        return "\(audio.codecName)\(atmos) \(audio.channels)ch \(audio.sampleRate) Hz"
    }

    private static func audioPath(_ audio: AudioStreamInfo?, plan: AudioPlan?) -> String {
        guard let audio else { return "" }
        switch plan {
        case .passthrough: return "compressed → AVSampleBufferAudioRenderer"
        case .decode(let decoder): return "FFmpeg \(decoder.codecName) → PCM → AVSampleBufferAudioRenderer"
        case nil: return "unsupported (\(audio.codecName)), video only"
        }
    }

    private static func describe(_ network: NetworkStats) -> String {
        String(format: "download %.1f Mbit/s, file needs %.1f Mbit/s", network.downloadBitsPerSecond / 1e6, network.fileBitsPerSecond / 1e6)
    }
}
