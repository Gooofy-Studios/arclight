import CFFmpeg
import AVFoundation
import UIKit

@MainActor
public final class PlayerEngine: ObservableObject {
    private static let undecodableFrameThreshold = 48
    private static let readinessPollInterval = Duration.milliseconds(50)
    private static let readinessTimeout = Duration.seconds(3)

    public let displayLayer = AVSampleBufferDisplayLayer()

    @Published public private(set) var diagnostics = PlaybackDiagnostics()
    @Published public private(set) var currentTime: Double = 0
    @Published public private(set) var duration: Double = 0
    @Published public private(set) var isPlaying = false
    @Published public private(set) var isLoading = false
    @Published public private(set) var audioStreamIndex: Int?
    @Published public private(set) var errorMessage: String?

    private let audioRenderer = AVSampleBufferAudioRenderer()
    private let synchronizer = AVSampleBufferRenderSynchronizer()
    private var feedLoop: FeedLoop?
    private var media: PreparedMedia?
    private var loadGeneration = 0
    private var timer: Timer?
    private var input: MediaInput?
    private var isBaseLayer = false
    private var frameCountBaseline: (total: Int, corrupted: Int)?
    private var timeObserver: Any?
    private var clockStart: Task<Void, Never>?

    public init() {
        displayLayer.videoGravity = .resizeAspect
        synchronizer.addRenderer(displayLayer)
        synchronizer.addRenderer(audioRenderer)
        configureAudioSession()
        observeTime()
    }

    public var playbackTime: Double {
        synchronizer.currentTime().seconds
    }

    public func open(_ input: MediaInput, startAt seconds: Double = 0, audioStreamIndex: Int? = nil, forceBaseLayer: Bool = false) {
        self.input = input
        self.audioStreamIndex = audioStreamIndex
        load(input, forcedBaseLayerReason: forceBaseLayer ? "forced in settings" : nil, at: CMTime(seconds: seconds, preferredTimescale: 90_000))
        startTimer()
    }

    public func togglePlayback() {
        guard feedLoop != nil else { return }
        isPlaying.toggle()
        synchronizer.rate = isPlaying ? 1 : 0
    }

    public func seek(to seconds: Double) {
        guard let feedLoop else { return }
        let target = CMTime(seconds: max(0, min(seconds, duration)), preferredTimescale: 90_000)
        currentTime = target.seconds
        synchronizer.setRate(0, time: target)
        feedLoop.seek(to: target) { [weak self] in self?.startClock(at: target) }
    }

    public func selectAudioTrack(_ streamIndex: Int) {
        guard let feedLoop, streamIndex != audioStreamIndex else { return }
        let time = synchronizer.currentTime()
        synchronizer.setRate(0, time: time)
        feedLoop.switchAudio(to: streamIndex, at: time) { [weak self] in self?.audioSwitched(at: time) }
    }

    public func close() {
        timer?.invalidate()
        clockStart?.cancel()
        loadGeneration += 1
        stopFeeding()
        synchronizer.rate = 0
    }

    private func load(_ input: MediaInput, forcedBaseLayerReason: String?, at time: CMTime) {
        stopFeeding()
        captureFrameCountBaseline()
        loadGeneration += 1
        isLoading = true
        let generation = loadGeneration
        let audioStreamIndex = audioStreamIndex
        Task.detached(priority: .userInitiated) {
            let result = Result {
                try PreparedMedia(input: input, audioStreamIndex: audioStreamIndex, forcedBaseLayerReason: forcedBaseLayerReason, startingAt: time)
            }
            await self.start(result, fileName: input.displayName, generation: generation, at: time)
        }
    }

    private func start(_ result: Result<PreparedMedia, Error>, fileName: String, generation: Int, at time: CMTime) {
        guard generation == loadGeneration else { return }
        do {
            let media = try result.get()
            self.media = media
            if case .baseLayer = media.videoPlan.path { isBaseLayer = true } else { isBaseLayer = false }
            diagnostics = PlaybackDiagnostics(fileName: fileName, media: media)
            duration = media.demuxer.duration
            audioStreamIndex = media.demuxer.audioStreamIndex

            let loop = FeedLoop(demuxer: media.demuxer, videoPlan: media.videoPlan, audioPlan: media.audioPlan, startTime: time,
                                videoRenderer: displayLayer.sampleBufferRenderer, audioRenderer: audioRenderer)
            feedLoop = loop
            loop.start()
            isPlaying = true
            startClock(at: time)
        } catch {
            isLoading = false
            errorMessage = error.localizedDescription
        }
    }

    private func audioSwitched(at time: CMTime) {
        guard let feedLoop, var media else { return }
        media.audioPlan = feedLoop.audioPlan
        self.media = media
        audioStreamIndex = media.demuxer.audioStreamIndex
        diagnostics = PlaybackDiagnostics(fileName: input?.displayName ?? "", media: media)
        startClock(at: time)
    }

    private func startClock(at time: CMTime) {
        clockStart?.cancel()
        clockStart = Task { [weak self] in
            await self?.waitForRenderers()
            guard let self, !Task.isCancelled else { return }
            synchronizer.setRate(isPlaying ? 1 : 0, time: time)
            isLoading = false
        }
    }

    private func waitForRenderers() async {
        let deadline = ContinuousClock.now + Self.readinessTimeout
        while !renderersHaveEnoughData, ContinuousClock.now < deadline, !Task.isCancelled {
            try? await Task.sleep(for: Self.readinessPollInterval)
        }
    }

    private var renderersHaveEnoughData: Bool {
        let audioReady = media?.audioPlan == nil || audioRenderer.hasSufficientMediaDataForReliablePlaybackStart
        return audioReady && displayLayer.sampleBufferRenderer.hasSufficientMediaDataForReliablePlaybackStart
    }

    private func stopFeeding() {
        feedLoop?.stop()
        feedLoop = nil
        media = nil
        displayLayer.sampleBufferRenderer.flush(removingDisplayedImage: true, completionHandler: nil)
        audioRenderer.flush()
    }

    private func startTimer() {
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.tick() }
        }
    }

    private func observeTime() {
        timeObserver = synchronizer.addPeriodicTimeObserver(forInterval: CMTime(value: 1, timescale: 4), queue: .main) { [weak self] time in
            MainActor.assumeIsolated { self?.currentTime = time.seconds }
        }
    }

    private func tick() {
        diagnostics.updateLive(
            converterStats: feedLoop?.converterStats, videoRenderer: displayLayer.sampleBufferRenderer,
            audioRenderer: audioRenderer, network: media?.demuxer.network, screen: UIScreen.main
        )
        fallBackToBaseLayerIfVideoFailed()
        loadFrameCounters()
    }

    private func loadFrameCounters() {
        guard #available(iOS 18.0, *) else { return }
        displayLayer.sampleBufferRenderer.loadVideoPerformanceMetrics { [weak self] metrics in
            guard let metrics else { return }
            DispatchQueue.main.async { self?.showFrameCounters(metrics) }
        }
    }

    @available(iOS 18.0, *)
    private func showFrameCounters(_ metrics: AVVideoPerformanceMetrics) {
        diagnostics.frameCounters = "total \(metrics.totalNumberOfFrames), dropped \(metrics.numberOfDroppedFrames), corrupted \(metrics.numberOfCorruptedFrames), delay \(String(format: "%.3f", metrics.totalAccumulatedFrameDelay)) s"
        if isUndecodable(metrics) { handleUndecodableVideo() }
    }

    private func captureFrameCountBaseline() {
        frameCountBaseline = nil
        guard #available(iOS 18.0, *) else { return }
        displayLayer.sampleBufferRenderer.loadVideoPerformanceMetrics { [weak self] metrics in
            let baseline = (total: metrics?.totalNumberOfFrames ?? 0, corrupted: metrics?.numberOfCorruptedFrames ?? 0)
            DispatchQueue.main.async { self?.frameCountBaseline = baseline }
        }
    }

    @available(iOS 18.0, *)
    private func isUndecodable(_ metrics: AVVideoPerformanceMetrics) -> Bool {
        guard feedLoop != nil, let baseline = frameCountBaseline else { return false }
        let total = metrics.totalNumberOfFrames - baseline.total
        let corrupted = metrics.numberOfCorruptedFrames - baseline.corrupted
        return corrupted >= Self.undecodableFrameThreshold && corrupted * 10 >= total * 9
    }

    private func handleUndecodableVideo() {
        if canFallBackToBaseLayer {
            fallBackToBaseLayer(reason: "Dolby Vision frames failed to decode")
        } else {
            stop(with: "This file's video can't be decoded")
        }
    }

    private func fallBackToBaseLayerIfVideoFailed() {
        guard displayLayer.sampleBufferRenderer.status == .failed, canFallBackToBaseLayer else { return }
        fallBackToBaseLayer(reason: "DV renderer failed: \(displayLayer.sampleBufferRenderer.error?.localizedDescription ?? "unknown")")
    }

    private var canFallBackToBaseLayer: Bool {
        !isBaseLayer && media?.videoPlan.dolbyVisionOut != nil
    }

    private func fallBackToBaseLayer(reason: String) {
        guard let input else { return }
        load(input, forcedBaseLayerReason: reason, at: synchronizer.currentTime())
    }

    private func stop(with message: String) {
        stopFeeding()
        synchronizer.rate = 0
        isPlaying = false
        errorMessage = message
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .moviePlayback)
        try? session.setSupportsMultichannelContent(true)
        try? session.setActive(true)
    }
}
