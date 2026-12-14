import CFFmpeg
import Foundation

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

extension VideoStreamInfo {
    init(_ stream: UnsafeMutablePointer<AVStream>) {
        let params = stream.pointee.codecpar.pointee
        let frameRate = stream.pointee.avg_frame_rate
        self.init(
            codecID: params.codec_id,
            profile: params.profileName,
            width: params.width,
            height: params.height,
            frameRate: frameRate.den == 0 ? 0 : Double(frameRate.num) / Double(frameRate.den),
            extradata: params.extradataBytes,
            colorPrimaries: params.color_primaries,
            colorTransfer: params.color_trc,
            colorSpace: params.color_space,
            colorRange: params.color_range,
            doviConfig: params.sideData(AV_PKT_DATA_DOVI_CONF, as: AVDOVIDecoderConfigurationRecord.self).map(DolbyVisionConfig.init),
            masteringDisplay: params.sideData(AV_PKT_DATA_MASTERING_DISPLAY_METADATA, as: AVMasteringDisplayMetadata.self),
            contentLight: params.sideData(AV_PKT_DATA_CONTENT_LIGHT_LEVEL, as: AVContentLightMetadata.self)
        )
    }
}

extension AudioStreamInfo {
    init(_ stream: UnsafeMutablePointer<AVStream>) {
        let params = stream.pointee.codecpar.pointee
        self.init(
            codecID: params.codec_id,
            codecName: String(cString: avcodec_get_name(params.codec_id)),
            profile: params.profile,
            sampleRate: params.sample_rate,
            channels: params.ch_layout.nb_channels,
            frameSize: params.frame_size,
            extradata: params.extradataBytes
        )
    }
}

private extension AVCodecParameters {
    var profileName: String {
        let idc = profile != AV_PROFILE_UNKNOWN ? profile : avcProfileIDC
        return avcodec_profile_name(codec_id, idc).map { String(cString: $0) } ?? "profile \(idc)"
    }

    var avcProfileIDC: Int32 {
        guard codec_id == AV_CODEC_ID_H264, extradata_size > 1, extradata[0] == 1 else { return AV_PROFILE_UNKNOWN }
        return Int32(extradata[1])
    }

    var extradataBytes: Data {
        guard let extradata, extradata_size > 0 else { return Data() }
        return Data(bytes: extradata, count: Int(extradata_size))
    }

    func sideData<T>(_ type: AVPacketSideDataType, as: T.Type) -> T? {
        guard let entry = av_packet_side_data_get(coded_side_data, nb_coded_side_data, type) else { return nil }
        return UnsafeRawPointer(entry.pointee.data).load(as: T.self)
    }
}
