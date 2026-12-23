import ArclightPlayer
import AVKit
import Shared

@MainActor
final class RemotePlaybackEngine: PlaybackEngine {
    private static var tick: TimeInterval { 0.5 }

    @Published private(set) var currentTime: Double = 0
    @Published private(set) var duration: Double = 0
    @Published private(set) var isPlaying = false
    let isLoading = false
    let errorMessage: String? = nil
    let diagnosticRows: [PlaybackDiagnostics.Row] = []
    let pictureInPictureSource = AVPictureInPictureController.ContentSource(playerLayer: AVPlayerLayer())
    let supportsAudioOffset = false
    let bufferedTime: Double = 0
    let downloadBytesPerSecond: Double? = nil
    var playbackTime: Double { currentTime }

    private var control: (DeviceControl) -> Void = { _ in }
    private var clock: Timer?

    func connect(control: @escaping (DeviceControl) -> Void) {
        self.control = control
        PlaybackAudioSession.activate()
        clock = Timer.scheduledTimer(withTimeInterval: Self.tick, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.advance() }
        }
    }

    func update(_ playback: DevicePlayback) {
        currentTime = playback.positionSeconds
        duration = playback.durationSeconds
        isPlaying = playback.isPlaying
    }

    func play() { control(DeviceControlPlay.shared) }

    func pause() { control(DeviceControlPause.shared) }

    func seek(to seconds: Double) { control(DeviceControlSeek(seconds: min(max(seconds, 0), duration))) }

    func setAudioOffset(_ seconds: Double) {}

    func setRate(_ rate: Double) {}

    func setVideoGravity(_ gravity: AVLayerVideoGravity) {}

    func close() {
        clock?.invalidate()
        clock = nil
    }

    private func advance() {
        guard isPlaying else { return }
        currentTime = min(currentTime + Self.tick, duration)
    }
}
