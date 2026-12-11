import CFFmpeg
import AVFoundation
import UIKit

@MainActor
public final class PlayerEngine: ObservableObject {
    public let displayLayer = AVSampleBufferDisplayLayer()

    @Published public private(set) var diagnostics = PlaybackDiagnostics()
    @Published public private(set) var currentTime: Double = 0
    @Published public private(set) var duration: Double = 0
    @Published public private(set) var isPlaying = false
    @Published public private(set) var errorMessage: String?

    private let audioRenderer = AVSampleBufferAudioRenderer()
    private let synchronizer = AVSampleBufferRenderSynchronizer()
    private var feedLoop: FeedLoop?
    private var timer: Timer?
    private var input: MediaInput?
    private var isBaseLayer = false

    public init() {
        displayLayer.videoGravity = .resizeAspect
        synchronizer.addRenderer(displayLayer)
        synchronizer.addRenderer(audioRenderer)
        configureAudioSession()
    }

    public func open(_ input: MediaInput, startAt seconds: Double = 0, forceBaseLayer: Bool = false) {
        self.input = input
        load(input, forcedBaseLayerReason: forceBaseLayer ? "forced in settings" : nil, at: CMTime(seconds: seconds, preferredTimescale: 90_000))
        startTimer()
    }

    public func togglePlayback() {
        isPlaying.toggle()
        synchronizer.rate = isPlaying ? 1 : 0
    }

    public func seek(to seconds: Double) {
        guard let feedLoop else { return }
        let target = CMTime(seconds: max(0, min(seconds, duration)), preferredTimescale: 90_000)
        synchronizer.setRate(0, time: target)
        feedLoop.seek(to: target) { [weak self] in
            guard let self else { return }
            synchronizer.setRate(isPlaying ? 1 : 0, time: target)
        }
    }

    public func close() {
        timer?.invalidate()
        feedLoop?.stop()
        feedLoop = nil
        synchronizer.rate = 0
        displayLayer.sampleBufferRenderer.flush(removingDisplayedImage: true, completionHandler: nil)
        audioRenderer.flush()
    }

    private func load(_ input: MediaInput, forcedBaseLayerReason: String?, at time: CMTime) {
        feedLoop?.stop()
        displayLayer.sampleBufferRenderer.flush(removingDisplayedImage: true, completionHandler: nil)
        audioRenderer.flush()
        do {
            let demuxer = try Demuxer(input: input)
            let plan = try VideoPlanner.plan(for: demuxer.video, forcedBaseLayerReason: forcedBaseLayerReason)
            let audioFormat = demuxer.audio.flatMap(FormatDescriptions.audio)
            if case .baseLayer = plan.path { isBaseLayer = true } else { isBaseLayer = false }
            diagnostics = PlaybackDiagnostics(fileName: input.displayName, demuxer: demuxer, plan: plan, audioFormat: audioFormat)
            duration = demuxer.duration

            let loop = FeedLoop(demuxer: demuxer, videoPlan: plan, audioFormat: audioFormat,
                                videoRenderer: displayLayer.sampleBufferRenderer, audioRenderer: audioRenderer)
            feedLoop = loop
            if time > .zero { demuxer.seek(to: time.seconds) }
            loop.start()
            isPlaying = true
            synchronizer.setRate(1, time: time)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    private func startTimer() {
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.tick() }
        }
    }

    private func tick() {
        currentTime = synchronizer.currentTime().seconds
        diagnostics.updateLive(
            converterStats: feedLoop?.converterStats, videoRenderer: displayLayer.sampleBufferRenderer,
            audioRenderer: audioRenderer, screen: UIScreen.main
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
    }

    private func fallBackToBaseLayerIfVideoFailed() {
        guard displayLayer.sampleBufferRenderer.status == .failed, !isBaseLayer, let input else { return }
        let reason = displayLayer.sampleBufferRenderer.error?.localizedDescription ?? "unknown"
        load(input, forcedBaseLayerReason: "DV renderer failed: \(reason)", at: synchronizer.currentTime())
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .moviePlayback)
        try? session.setSupportsMultichannelContent(true)
        try? session.setActive(true)
    }
}
