import CoreMedia

enum AudioPlan {
    case passthrough(CMAudioFormatDescription)
    case decode(AudioDecoder)

    static func make(for demuxer: Demuxer) -> AudioPlan? {
        guard let audio = demuxer.audio else { return nil }
        if let format = FormatDescriptions.passthroughAudio(audio) { return .passthrough(format) }
        return demuxer.audioParameters.flatMap(AudioDecoder.init).map(AudioPlan.decode)
    }
}
