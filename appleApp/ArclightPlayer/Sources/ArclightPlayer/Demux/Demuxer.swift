import CFFmpeg
import CoreMedia
import Foundation

enum DemuxerError: LocalizedError {
    case source(Error)
    case open(Int32)
    case streamInfo(Int32)
    case noVideo

    var errorDescription: String? {
        switch self {
        case .source(let error): "Couldn't read the file: \(error)"
        case .open(let code): "avformat_open_input failed (\(code))"
        case .streamInfo(let code): "avformat_find_stream_info failed (\(code))"
        case .noVideo: "No video stream"
        }
    }
}

final class Demuxer {
    let containerName: String
    let duration: Double
    private(set) var video: VideoStreamInfo
    private(set) var audio: AudioStreamInfo?

    private var context: UnsafeMutablePointer<AVFormatContext>?
    private let videoIndex: Int32
    private var audioIndex: Int32
    private var subtitleIndex: Int32
    private var convertsAnnexB = false
    private let packet = av_packet_alloc()
    private let source: HTTPByteSource
    private let bufferSeconds: Double?
    private let customIO: CustomIOContext

    init(input: MediaInput, audioStreamIndex: Int?, subtitleStreamIndex: Int?) throws {
        do {
            source = try HTTPByteSource(url: input.url, headers: input.headers)
        } catch {
            throw DemuxerError.source(error)
        }
        bufferSeconds = input.bufferSeconds
        customIO = CustomIOContext(source: source)
        let context = try Self.openContext(input, io: customIO)
        self.context = context

        videoIndex = av_find_best_stream(context, AVMEDIA_TYPE_VIDEO, -1, -1, nil, 0)
        guard videoIndex >= 0 else { throw DemuxerError.noVideo }
        audioIndex = Self.stream(audioStreamIndex, of: AVMEDIA_TYPE_AUDIO, in: context)
            ?? av_find_best_stream(context, AVMEDIA_TYPE_AUDIO, -1, videoIndex, nil, 0)
        subtitleIndex = Self.stream(subtitleStreamIndex, of: AVMEDIA_TYPE_SUBTITLE, in: context) ?? -1

        Self.discardUnusedStreams(context, keeping: [videoIndex, audioIndex, subtitleIndex])
        containerName = String(cString: context.pointee.iformat.pointee.name)
        duration = Double(context.pointee.duration) / Double(AV_TIME_BASE)
        video = VideoStreamInfo(context.pointee.streams[Int(videoIndex)]!)
        audio = audioIndex >= 0 ? AudioStreamInfo(context.pointee.streams[Int(audioIndex)]!) : nil
        if !hasConfigurationRecord {
            normalizeAnnexB()
        }
        if video.codecID == AV_CODEC_ID_HEVC, HEVCConfigurationRecord.isValid(video.extradata) {
            inspectFirstKeyframe()
        }
    }

    deinit {
        var packet = packet
        av_packet_free(&packet)
        avformat_close_input(&context)
    }

    var audioStreamIndex: Int? {
        audioIndex >= 0 ? Int(audioIndex) : nil
    }

    var audioParameters: UnsafePointer<AVCodecParameters>? {
        guard let context, audioIndex >= 0 else { return nil }
        return UnsafePointer(context.pointee.streams[Int(audioIndex)]!.pointee.codecpar)
    }

    var subtitleParameters: UnsafePointer<AVCodecParameters>? {
        guard let context, subtitleIndex >= 0 else { return nil }
        return UnsafePointer(context.pointee.streams[Int(subtitleIndex)]!.pointee.codecpar)
    }

    var network: NetworkStats? {
        guard let downloadRate = source.averageBitsPerSecond, duration > 0 else { return nil }
        return NetworkStats(downloadBitsPerSecond: downloadRate, fileBitsPerSecond: Double(source.size) * 8 / duration)
    }

    var downloadedBytes: Int64 {
        source.totalBytesReceived
    }

    var bufferedSeconds: Double {
        source.size > 0 ? Double(source.bufferedEnd) / Double(source.size) * duration : 0
    }

    func readPacket() -> MediaPacket? {
        guard let context, let packet else { return nil }
        while av_read_frame(context, packet) >= 0 {
            defer { av_packet_unref(packet) }
            let kind: MediaPacket.Kind
            switch packet.pointee.stream_index {
            case videoIndex: kind = .video
            case audioIndex: kind = .audio
            case subtitleIndex: kind = .subtitle
            default: continue
            }
            let timeBase = context.pointee.streams[Int(packet.pointee.stream_index)]!.pointee.time_base
            let data = Data(bytes: packet.pointee.data, count: Int(packet.pointee.size))
            return MediaPacket(
                kind: kind,
                data: kind == .video && convertsAnnexB ? AnnexB.lengthPrefixed(data) : data,
                pts: Self.time(packet.pointee.pts, timeBase),
                dts: Self.time(packet.pointee.dts, timeBase),
                duration: Self.time(packet.pointee.duration, timeBase),
                isKeyframe: packet.pointee.flags & AV_PKT_FLAG_KEY != 0
            )
        }
        return nil
    }

    func startDownloadingAhead() {
        source.startDownloadingAhead(bufferSeconds.map { BufferWindow(seconds: $0, duration: duration, size: source.size) })
    }

    func seek(to seconds: Double) {
        guard let context else { return }
        let timeBase = context.pointee.streams[Int(videoIndex)]!.pointee.time_base
        let timestamp = Int64(seconds * Double(timeBase.den) / Double(timeBase.num))
        av_seek_frame(context, videoIndex, timestamp, AVSEEK_FLAG_BACKWARD)
    }

    func selectAudio(streamIndex: Int) {
        guard let context, let index = Self.stream(streamIndex, of: AVMEDIA_TYPE_AUDIO, in: context), index != audioIndex else { return }
        Self.swapStream(from: audioIndex, to: index, in: context)
        audioIndex = index
        audio = AudioStreamInfo(context.pointee.streams[Int(index)]!)
    }

    func selectSubtitle(streamIndex: Int?) {
        guard let context else { return }
        let index = Self.stream(streamIndex, of: AVMEDIA_TYPE_SUBTITLE, in: context) ?? -1
        Self.swapStream(from: subtitleIndex, to: index, in: context)
        subtitleIndex = index
    }

    private static func openContext(_ input: MediaInput, io: CustomIOContext) throws -> UnsafeMutablePointer<AVFormatContext> {
        var context = avformat_alloc_context()
        context?.pointee.pb = io.context
        context?.pointee.flags |= AVFMT_FLAG_CUSTOM_IO
        let openResult = avformat_open_input(&context, input.url.absoluteString, nil, nil)
        guard openResult >= 0, let context else { throw DemuxerError.open(openResult) }
        let infoResult = avformat_find_stream_info(context, nil)
        guard infoResult >= 0 else { throw DemuxerError.streamInfo(infoResult) }
        if String(cString: context.pointee.iformat.pointee.name) == "avi" {
            context.pointee.flags |= AVFMT_FLAG_GENPTS
        }
        return context
    }

    private static func stream(_ index: Int?, of type: AVMediaType, in context: UnsafeMutablePointer<AVFormatContext>) -> Int32? {
        guard let index, index >= 0, index < Int(context.pointee.nb_streams),
              context.pointee.streams[index]!.pointee.codecpar.pointee.codec_type == type else { return nil }
        return Int32(index)
    }

    private static func swapStream(from old: Int32, to new: Int32, in context: UnsafeMutablePointer<AVFormatContext>) {
        if old >= 0 { context.pointee.streams[Int(old)]!.pointee.discard = AVDISCARD_ALL }
        if new >= 0 { context.pointee.streams[Int(new)]!.pointee.discard = AVDISCARD_DEFAULT }
    }

    private static func discardUnusedStreams(_ context: UnsafeMutablePointer<AVFormatContext>, keeping indices: [Int32]) {
        for index in 0..<Int32(context.pointee.nb_streams) where !indices.contains(index) {
            context.pointee.streams[Int(index)]!.pointee.discard = AVDISCARD_ALL
        }
    }

    private var hasConfigurationRecord: Bool {
        video.codecID == AV_CODEC_ID_HEVC ? HEVCConfigurationRecord.isValid(video.extradata) : video.extradata.first == 1
    }

    private func normalizeAnnexB() {
        guard let keyframe = firstVideoKeyframe(), AnnexB.startsWithStartCode(keyframe),
              let record = AnnexB.configurationRecord(codecID: video.codecID, from: [video.extradata, keyframe])
        else { return }
        video.extradata = record
        convertsAnnexB = true
    }

    private func inspectFirstKeyframe() {
        let needsParameterSets = !HEVCConfigurationRecord.hasParameterSets(video.extradata)
        guard needsParameterSets || video.doviConfig != nil, let keyframe = firstVideoKeyframe() else { return }
        if needsParameterSets {
            video.extradata = HEVCConfigurationRecord.withParameterSets(video.extradata, from: keyframe)
        }
        video.hasDolbyVisionData = HEVCNalUnits.containsRPU(keyframe, lengthSize: HEVCConfigurationRecord.nalLengthSize(video.extradata))
    }

    private func firstVideoKeyframe() -> Data? {
        defer { seek(to: 0) }
        while let packet = readPacket() {
            if packet.kind == .video, packet.isKeyframe { return packet.data }
        }
        return nil
    }

    private static func time(_ value: Int64, _ timeBase: AVRational) -> CMTime {
        guard value != Int64.min else { return .invalid }
        return CMTime(value: value * Int64(timeBase.num), timescale: timeBase.den)
    }
}
