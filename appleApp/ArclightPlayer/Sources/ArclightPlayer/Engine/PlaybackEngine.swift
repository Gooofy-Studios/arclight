import AVFoundation

@MainActor
public protocol PlaybackEngine: ObservableObject {
    var currentTime: Double { get }
    var duration: Double { get }
    var isPlaying: Bool { get }
    var isLoading: Bool { get }
    var errorMessage: String? { get }
    var playbackTime: Double { get }
    var diagnosticRows: [PlaybackDiagnostics.Row] { get }

    func togglePlayback()
    func seek(to seconds: Double)
    func close()
}

enum PlaybackAudioSession {
    static func activate() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .moviePlayback)
        try? session.setSupportsMultichannelContent(true)
        try? session.setActive(true)
    }
}
