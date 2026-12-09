import AVFoundation
import UIKit

@MainActor
final class PlayerEngine: ObservableObject {
    let displayLayer = AVSampleBufferDisplayLayer()

    @Published private(set) var diagnostics = PlaybackDiagnostics()
    @Published private(set) var currentTime: Double = 0
    @Published private(set) var duration: Double = 0
    @Published private(set) var isPlaying = false
    @Published private(set) var errorMessage: String?

    private let audioRenderer = AVSampleBufferAudioRenderer()
    private let synchronizer = AVSampleBufferRenderSynchronizer()
    private var feedLoop: FeedLoop?
    private var timer: Timer?
    private var url: URL?
    private var isBaseLayer = false

    init() {
        displayLayer.videoGravity = .resizeAspect
        synchronizer.addRenderer(displayLayer)
        synchronizer.addRenderer(audioRenderer)
        configureAudioSession()
    }

    func open(_ url: URL, forceBaseLayer: Bool) {
        self.url = url
        load(url, forcedBaseLayerReason: forceBaseLayer ? "forced in settings" : nil, at: .zero)
        startTimer()
    }

    func togglePlayback() {
        isPlaying.toggle()
        synchronizer.rate = isPlaying ? 1 : 0
    }

    func seek(to seconds: Double) {
        guard let feedLoop else { return }
        DiagnosticsLog.append("seek \(currentTime) -> \(seconds)")
        let target = CMTime(seconds: max(0, min(seconds, duration)), preferredTimescale: 90_000)
        synchronizer.setRate(0, time: target)
        feedLoop.seek(to: target) { [weak self] in
            guard let self else { return }
            synchronizer.setRate(isPlaying ? 1 : 0, time: target)
        }
    }

    func close() {
        timer?.invalidate()
        feedLoop?.stop()
        feedLoop = nil
        synchronizer.rate = 0
        displayLayer.sampleBufferRenderer.flush(removingDisplayedImage: true, completionHandler: nil)
        audioRenderer.flush()
    }

    private func load(_ url: URL, forcedBaseLayerReason: String?, at time: CMTime) {
        feedLoop?.stop()
        displayLayer.sampleBufferRenderer.flush(removingDisplayedImage: true, completionHandler: nil)
        audioRenderer.flush()
        do {
            let demuxer = try Demuxer(path: url.path)
            let plan = try VideoPlanner.plan(for: demuxer.video, forcedBaseLayerReason: forcedBaseLayerReason)
            let audioFormat = demuxer.audio.flatMap(FormatDescriptions.audio)
            if case .baseLayer = plan.path { isBaseLayer = true } else { isBaseLayer = false }
            diagnostics = PlaybackDiagnostics(fileName: url.lastPathComponent, demuxer: demuxer, plan: plan, audioFormat: audioFormat)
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
        DiagnosticsLog.append(time: currentTime, diagnostics)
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
        guard displayLayer.sampleBufferRenderer.status == .failed, !isBaseLayer, let url else { return }
        let reason = displayLayer.sampleBufferRenderer.error?.localizedDescription ?? "unknown"
        load(url, forcedBaseLayerReason: "DV renderer failed: \(reason)", at: synchronizer.currentTime())
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .moviePlayback)
        try? session.setSupportsMultichannelContent(true)
        try? session.setActive(true)
    }
}
