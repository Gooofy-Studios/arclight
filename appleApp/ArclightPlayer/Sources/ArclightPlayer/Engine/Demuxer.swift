import CFFmpeg
import CoreMedia
import Foundation

struct MediaPacket {
    enum Kind { case video, audio }

    let kind: Kind
    let data: Data
    let pts: CMTime
    let dts: CMTime
    let duration: CMTime
    let isKeyframe: Bool
}

struct VideoStreamInfo {
    let codecID: AVCodecID
    let profile: String
    let width: Int32
    let height: Int32
    let frameRate: Double
    var extradata: Data
    let colorPrimaries: AVColorPrimaries
    let colorTransfer: AVColorTransferCharacteristic
    let colorSpace: AVColorSpace
    let colorRange: AVColorRange
    let doviConfig: DolbyVisionConfig?
    let masteringDisplay: AVMasteringDisplayMetadata?
    let contentLight: AVContentLightMetadata?
    var hasDolbyVisionData = false
}

struct AudioStreamInfo {
    let codecID: AVCodecID
    let codecName: String
    let profile: Int32
    let sampleRate: Int32
    let channels: Int32
    let frameSize: Int32
    let extradata: Data
}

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
    private let packet = av_packet_alloc()
    private let customIO: CustomIOContext?

    init(input: MediaInput, audioStreamIndex: Int?) throws {
        customIO = try Self.customIO(for: input)
        var context = avformat_alloc_context()
        if let customIO {
            context?.pointee.pb = customIO.context
            context?.pointee.flags |= AVFMT_FLAG_CUSTOM_IO
        }
        let openResult = avformat_open_input(&context, Self.path(of: input), nil, nil)
        guard openResult >= 0, let context else { throw DemuxerError.open(openResult) }
        self.context = context

        let infoResult = avformat_find_stream_info(context, nil)
        guard infoResult >= 0 else { throw DemuxerError.streamInfo(infoResult) }

        videoIndex = av_find_best_stream(context, AVMEDIA_TYPE_VIDEO, -1, -1, nil, 0)
        guard videoIndex >= 0 else { throw DemuxerError.noVideo }
        audioIndex = Demuxer.audioStream(audioStreamIndex, in: context)
            ?? av_find_best_stream(context, AVMEDIA_TYPE_AUDIO, -1, videoIndex, nil, 0)

        Demuxer.discardUnusedStreams(context, keeping: [videoIndex, audioIndex])
        containerName = String(cString: context.pointee.iformat.pointee.name)
        duration = Double(context.pointee.duration) / Double(AV_TIME_BASE)
        video = Demuxer.videoInfo(context.pointee.streams[Int(videoIndex)]!)
        audio = audioIndex >= 0 ? Demuxer.audioInfo(context.pointee.streams[Int(audioIndex)]!) : nil
        if video.codecID == AV_CODEC_ID_HEVC, HEVCConfigurationRecord.isValid(video.extradata) {
            inspectFirstKeyframe()
        }
    }

    var audioParameters: UnsafePointer<AVCodecParameters>? {
        guard let context, audioIndex >= 0 else { return nil }
        return UnsafePointer(context.pointee.streams[Int(audioIndex)]!.pointee.codecpar)
    }

    var network: NetworkStats? {
        guard let source = customIO?.source as? HTTPByteSource, let downloadRate = source.averageBitsPerSecond, duration > 0 else { return nil }
        return NetworkStats(downloadBitsPerSecond: downloadRate, fileBitsPerSecond: Double(source.size) * 8 / duration)
    }

    deinit {
        var packet = packet
        av_packet_free(&packet)
        avformat_close_input(&context)
    }

    private static func customIO(for input: MediaInput) throws -> CustomIOContext? {
        guard case .http(let url, let headers) = input else { return nil }
        do {
            return CustomIOContext(source: try HTTPByteSource(url: url, headers: headers))
        } catch {
            throw DemuxerError.source(error)
        }
    }

    private static func path(of input: MediaInput) -> String {
        switch input {
        case .file(let url): url.path
        case .http(let url, _): url.absoluteString
        }
    }

    func readPacket() -> MediaPacket? {
        guard let context, let packet else { return nil }
        while av_read_frame(context, packet) >= 0 {
            defer { av_packet_unref(packet) }
            let kind: MediaPacket.Kind
            switch packet.pointee.stream_index {
            case videoIndex: kind = .video
            case audioIndex: kind = .audio
            default: continue
            }
            let timeBase = context.pointee.streams[Int(packet.pointee.stream_index)]!.pointee.time_base
            return MediaPacket(
                kind: kind,
                data: Data(bytes: packet.pointee.data, count: Int(packet.pointee.size)),
                pts: Demuxer.time(packet.pointee.pts, timeBase),
                dts: Demuxer.time(packet.pointee.dts, timeBase),
                duration: Demuxer.time(packet.pointee.duration, timeBase),
                isKeyframe: packet.pointee.flags & AV_PKT_FLAG_KEY != 0
            )
        }
        return nil
    }

    func seek(to seconds: Double) {
        guard let context else { return }
        let timeBase = context.pointee.streams[Int(videoIndex)]!.pointee.time_base
        let timestamp = Int64(seconds * Double(timeBase.den) / Double(timeBase.num))
        av_seek_frame(context, videoIndex, timestamp, AVSEEK_FLAG_BACKWARD)
    }

    var audioStreamIndex: Int? {
        audioIndex >= 0 ? Int(audioIndex) : nil
    }

    func selectAudio(streamIndex: Int) {
        guard let context, let index = Demuxer.audioStream(streamIndex, in: context), index != audioIndex else { return }
        if audioIndex >= 0 { context.pointee.streams[Int(audioIndex)]!.pointee.discard = AVDISCARD_ALL }
        context.pointee.streams[Int(index)]!.pointee.discard = AVDISCARD_DEFAULT
        audioIndex = index
        audio = Demuxer.audioInfo(context.pointee.streams[Int(index)]!)
    }

    private static func audioStream(_ index: Int?, in context: UnsafeMutablePointer<AVFormatContext>) -> Int32? {
        guard let index, index >= 0, index < Int(context.pointee.nb_streams),
              context.pointee.streams[index]!.pointee.codecpar.pointee.codec_type == AVMEDIA_TYPE_AUDIO else { return nil }
        return Int32(index)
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

    private static func discardUnusedStreams(_ context: UnsafeMutablePointer<AVFormatContext>, keeping indices: [Int32]) {
        for index in 0..<Int32(context.pointee.nb_streams) where !indices.contains(index) {
            context.pointee.streams[Int(index)]!.pointee.discard = AVDISCARD_ALL
        }
    }

    private static func videoInfo(_ stream: UnsafeMutablePointer<AVStream>) -> VideoStreamInfo {
        let params = stream.pointee.codecpar.pointee
        let frameRate = stream.pointee.avg_frame_rate
        return VideoStreamInfo(
            codecID: params.codec_id,
            profile: profileName(params),
            width: params.width,
            height: params.height,
            frameRate: frameRate.den == 0 ? 0 : Double(frameRate.num) / Double(frameRate.den),
            extradata: extradata(params),
            colorPrimaries: params.color_primaries,
            colorTransfer: params.color_trc,
            colorSpace: params.color_space,
            colorRange: params.color_range,
            doviConfig: sideData(params, AV_PKT_DATA_DOVI_CONF, as: AVDOVIDecoderConfigurationRecord.self).map(DolbyVisionConfig.init),
            masteringDisplay: sideData(params, AV_PKT_DATA_MASTERING_DISPLAY_METADATA, as: AVMasteringDisplayMetadata.self),
            contentLight: sideData(params, AV_PKT_DATA_CONTENT_LIGHT_LEVEL, as: AVContentLightMetadata.self)
        )
    }

    private static func profileName(_ params: AVCodecParameters) -> String {
        let idc = params.profile != AV_PROFILE_UNKNOWN ? params.profile : avcProfileIDC(params)
        return avcodec_profile_name(params.codec_id, idc).map { String(cString: $0) } ?? "profile \(idc)"
    }

    private static func avcProfileIDC(_ params: AVCodecParameters) -> Int32 {
        guard params.codec_id == AV_CODEC_ID_H264, params.extradata_size > 1, params.extradata[0] == 1 else { return AV_PROFILE_UNKNOWN }
        return Int32(params.extradata[1])
    }

    private static func audioInfo(_ stream: UnsafeMutablePointer<AVStream>) -> AudioStreamInfo {
        let params = stream.pointee.codecpar.pointee
        return AudioStreamInfo(
            codecID: params.codec_id,
            codecName: String(cString: avcodec_get_name(params.codec_id)),
            profile: params.profile,
            sampleRate: params.sample_rate,
            channels: params.ch_layout.nb_channels,
            frameSize: params.frame_size,
            extradata: extradata(params)
        )
    }

    private static func extradata(_ params: AVCodecParameters) -> Data {
        guard let bytes = params.extradata, params.extradata_size > 0 else { return Data() }
        return Data(bytes: bytes, count: Int(params.extradata_size))
    }

    private static func sideData<T>(_ params: AVCodecParameters, _ type: AVPacketSideDataType, as: T.Type) -> T? {
        guard let entry = av_packet_side_data_get(params.coded_side_data, params.nb_coded_side_data, type) else { return nil }
        return UnsafeRawPointer(entry.pointee.data).load(as: T.self)
    }

    private static func time(_ value: Int64, _ timeBase: AVRational) -> CMTime {
        guard value != Int64.min else { return .invalid }
        return CMTime(value: value * Int64(timeBase.num), timescale: timeBase.den)
    }
}
