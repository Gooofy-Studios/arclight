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
    var supportsAudioOffset: Bool { get }
    var supportsVolumeBoost: Bool { get }
    var bufferedTime: Double { get }
    var downloadBytesPerSecond: Double? { get }

    func play()
    func pause()
    func seek(to seconds: Double)
    func setAudioOffset(_ seconds: Double)
    func setVolumeBoost(_ gain: Double?)
    func setRate(_ rate: Double)
    func setVideoGravity(_ gravity: AVLayerVideoGravity)
    func close()
}

public extension PlaybackEngine {
    var supportsVolumeBoost: Bool { false }

    var playedFraction: Double { duration > 0 ? currentTime / duration : 0 }

    func setVolumeBoost(_ gain: Double?) {}

    func togglePlayback() {
        if isPlaying { pause() } else { play() }
    }
}
