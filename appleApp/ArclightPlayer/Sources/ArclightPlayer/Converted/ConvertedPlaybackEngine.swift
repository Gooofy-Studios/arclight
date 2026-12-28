import AVKit
import Combine

@MainActor
public final class ConvertedPlaybackEngine: PlaybackEngine {
    private static let timeUpdateInterval = CMTime(seconds: 0.5, preferredTimescale: 600)

    public let player = AVPlayer()
    public let playerLayer = AVPlayerLayer()

    @Published public private(set) var currentTime: Double = 0
    @Published public private(set) var duration: Double = 0
    @Published public private(set) var isPlaying = false
    @Published public private(set) var isLoading = false
    @Published public private(set) var errorMessage: String?
    @Published public private(set) var bufferedTime: Double = 0
    @Published public private(set) var downloadBytesPerSecond: Double?

    private var timeObserver: Any?
    private var subscriptions: Set<AnyCancellable> = []

    public init() {
        playerLayer.player = player
        playerLayer.videoGravity = .resizeAspect
        PlaybackAudioSession.activate()
    }

    public var supportsAudioOffset: Bool { false }

    public func setAudioOffset(_ seconds: Double) {}

    public var pictureInPictureSource: AVPictureInPictureController.ContentSource {
        AVPictureInPictureController.ContentSource(playerLayer: playerLayer)
    }

    public var playbackTime: Double {
        player.currentTime().seconds
    }

    public var diagnosticRows: [PlaybackDiagnostics.Row] {
        let event = player.currentItem?.accessLog()?.events.last
        let size = player.currentItem?.presentationSize ?? .zero
        return [
            PlaybackDiagnostics.Row(label: "Path", value: "Server HLS"),
            PlaybackDiagnostics.Row(label: "Video", value: "\(Int(size.width))x\(Int(size.height))"),
            PlaybackDiagnostics.Row(label: "Bitrate", value: event.map { Self.megabits($0.indicatedBitrate) } ?? "unknown"),
            PlaybackDiagnostics.Row(label: "Network", value: event.map { Self.megabits($0.observedBitrate) } ?? "unknown"),
        ]
    }

    public func open(_ url: URL, startAt seconds: Double) {
        stopObserving()
        isLoading = true
        duration = 0
        let item = AVPlayerItem(url: url)
        observe(item, startAt: seconds)
        player.replaceCurrentItem(with: item)
        observePlayer()
    }

    public func play() {
        player.play()
    }

    public func pause() {
        player.pause()
    }

    public func seek(to seconds: Double) {
        let target = max(0, min(seconds, duration))
        currentTime = target
        player.seek(to: CMTime(seconds: target, preferredTimescale: 600))
    }

    public func setRate(_ rate: Double) {
        player.defaultRate = Float(rate)
        if isPlaying { player.rate = Float(rate) }
    }

    public func setVideoGravity(_ gravity: AVLayerVideoGravity) {
        playerLayer.videoGravity = gravity
    }

    public func close() {
        player.pause()
        player.allowsExternalPlayback = false
        stopObserving()
        player.replaceCurrentItem(with: nil)
        PlaybackAudioSession.deactivate()
    }

    private func stopObserving() {
        timeObserver.map(player.removeTimeObserver)
        timeObserver = nil
        subscriptions.removeAll()
    }

    private func observe(_ item: AVPlayerItem, startAt seconds: Double) {
        item.publisher(for: \.status)
            .receive(on: DispatchQueue.main)
            .sink { [weak self, weak item] status in
                guard let self, let item else { return }
                switch status {
                case .readyToPlay: itemReady(item, startAt: seconds)
                case .failed: failed(item.error)
                default: break
                }
            }
            .store(in: &subscriptions)
    }

    private func observePlayer() {
        player.publisher(for: \.timeControlStatus)
            .receive(on: DispatchQueue.main)
            .sink { [weak self] status in
                self?.isPlaying = status != .paused
                if status == .playing { self?.isLoading = false }
            }
            .store(in: &subscriptions)
        timeObserver = player.addPeriodicTimeObserver(forInterval: Self.timeUpdateInterval, queue: .main) { [weak self] time in
            MainActor.assumeIsolated { self?.timeChanged(time.seconds) }
        }
    }

    private func timeChanged(_ seconds: Double) {
        currentTime = seconds
        guard let item = player.currentItem else { return }
        bufferedTime = item.loadedTimeRanges.map(\.timeRangeValue)
            .first { $0.containsTime(CMTime(seconds: seconds, preferredTimescale: 600)) }
            .map { $0.end.seconds } ?? seconds
        downloadBytesPerSecond = item.accessLog()?.events.last.map { $0.observedBitrate / 8 }.flatMap { $0 > 0 ? $0 : nil }
    }

    private func itemReady(_ item: AVPlayerItem, startAt seconds: Double) {
        guard duration == 0 else { return }
        duration = item.duration.seconds.isFinite ? item.duration.seconds : 0
        currentTime = seconds
        player.seek(to: CMTime(seconds: seconds, preferredTimescale: 600)) { [weak self] _ in
            Task { @MainActor in self?.player.play() }
        }
    }

    private func failed(_ error: Error?) {
        isLoading = false
        errorMessage = error?.localizedDescription ?? "The server stream failed"
    }

    private static func megabits(_ bitsPerSecond: Double) -> String {
        bitsPerSecond > 0 ? String(format: "%.1f Mbps", bitsPerSecond / 1_000_000) : "unknown"
    }
}
