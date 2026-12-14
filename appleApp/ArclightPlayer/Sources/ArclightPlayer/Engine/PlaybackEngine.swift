import AVKit
import Combine

@MainActor
public protocol PlaybackEngine: ObservableObject {
    var currentTime: Double { get }
    var duration: Double { get }
    var isPlaying: Bool { get }
    var isLoading: Bool { get }
    var errorMessage: String? { get }
    var playbackTime: Double { get }
    var diagnosticRows: [PlaybackDiagnostics.Row] { get }
    var pictureInPictureSource: AVPictureInPictureController.ContentSource { get }

    func play()
    func pause()
    func seek(to seconds: Double)
    func close()
}

public extension PlaybackEngine {
    func togglePlayback() {
        if isPlaying { pause() } else { play() }
    }
}
