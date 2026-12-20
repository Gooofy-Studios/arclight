import CoreMedia

enum AudioPlan {
    case passthrough(CMAudioFormatDescription)
    case decode(AudioDecoder)

    static func make(for demuxer: Demuxer, boost: VolumeBoost) -> AudioPlan? {
        guard let audio = demuxer.audio else { return nil }
        let decoder = { demuxer.audioParameters.flatMap { AudioDecoder(parameters: $0, boost: boost) } }
        if boost.isOn, let decoder = decoder() { return .decode(decoder) }
        if let format = AudioFormatDescription.passthrough(audio) { return .passthrough(format) }
        return decoder().map(AudioPlan.decode)
    }

    var isPassthrough: Bool {
        if case .passthrough = self { true } else { false }
    }
}
