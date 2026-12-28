import AVKit

@MainActor
public final class DirectPlaybackEngine: PlaybackEngine {
    private static let readinessPollInterval = Duration.milliseconds(50)
    private static let readinessTimeout = Duration.seconds(10)
    private static let dryMargin = CMTime(value: 1, timescale: 5)
    private static let resumeMargin = CMTime(value: 2, timescale: 1)

    public let displayLayer = AVSampleBufferDisplayLayer()
    public let imageSubtitles = ImageSubtitleTrack()

    @Published public private(set) var currentTime: Double = 0
    @Published public private(set) var duration: Double = 0
    @Published public private(set) var isPlaying = false
    @Published public private(set) var isLoading = false
    @Published public private(set) var errorMessage: String?
    @Published public private(set) var bufferedTime: Double = 0
    @Published public private(set) var downloadBytesPerSecond: Double?
    @Published private var diagnostics = PlaybackDiagnostics()

    private let audioRenderer = AVSampleBufferAudioRenderer()
    private let boost = VolumeBoost()
    private let synchronizer = AVSampleBufferRenderSynchronizer()
    private lazy var healthMonitor = VideoHealthMonitor(renderer: displayLayer.sampleBufferRenderer)
    private var input: MediaInput?
    private var audioStreamIndex: Int?
    private var subtitleStreamIndex: Int?
    private var audioOffset = CMTime.zero
    private var rate: Float = 1
    private var lastDownloadedBytes: Int64?
    private var media: PreparedMedia?
    private var feedLoop: FeedLoop?
    private var loadGeneration = 0
    private var timer: Timer?
    private var timeObserver: Any?
    private var clockStart: Task<Void, Never>?
    private var audioOutputObserver: NSObjectProtocol?
    private lazy var pictureInPictureDelegate = DirectPictureInPictureDelegate(engine: self)

    public init() {
        displayLayer.videoGravity = .resizeAspect
        audioRenderer.audioTimePitchAlgorithm = .spectral
        synchronizer.addRenderer(displayLayer)
        synchronizer.addRenderer(audioRenderer)
        PlaybackAudioSession.activate()
        observeTime()
        observeAudioOutput()
    }

    public var playbackTime: Double {
        synchronizer.currentTime().seconds
    }

    public var diagnosticRows: [PlaybackDiagnostics.Row] {
        diagnostics.rows
    }

    public var supportsAudioOffset: Bool { true }

    public var supportsVolumeBoost: Bool { true }

    public var pictureInPictureSource: AVPictureInPictureController.ContentSource {
        AVPictureInPictureController.ContentSource(sampleBufferDisplayLayer: displayLayer, playbackDelegate: pictureInPictureDelegate)
    }

    public func open(
        _ input: MediaInput,
        startAt seconds: Double = 0,
        audioStreamIndex: Int? = nil,
        subtitleStreamIndex: Int? = nil,
        prefersBaseLayer: Bool = false
    ) {
        self.input = input
        self.audioStreamIndex = audioStreamIndex
        self.subtitleStreamIndex = subtitleStreamIndex
        let reason = prefersBaseLayer ? "HDR10 preferred" : nil
        load(input, forcedBaseLayerReason: reason, at: CMTime(seconds: seconds, preferredTimescale: 90_000))
        startTimer()
    }

    public func play() {
        setPlaying(true)
    }

    public func pause() {
        setPlaying(false)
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

    public func selectImageSubtitle(_ streamIndex: Int?) {
        guard let feedLoop, streamIndex != subtitleStreamIndex else { return }
        subtitleStreamIndex = streamIndex
        guard let streamIndex else { return feedLoop.disableSubtitles() }
        let time = synchronizer.currentTime()
        synchronizer.setRate(0, time: time)
        feedLoop.switchSubtitle(to: streamIndex, at: time) { [weak self] in self?.startClock(at: time) }
    }

    public func setAudioOffset(_ seconds: Double) {
        let offset = CMTime(seconds: seconds, preferredTimescale: 90_000)
        guard offset != audioOffset else { return }
        audioOffset = offset
        guard let feedLoop else { return }
        let time = synchronizer.currentTime()
        synchronizer.setRate(0, time: time)
        feedLoop.shiftAudio(by: offset, at: time) { [weak self] in self?.startClock(at: time) }
    }

    public func setVolumeBoost(_ gain: Double?) {
        let wasOn = boost.isOn
        boost.set(gain: gain)
        guard boost.isOn != wasOn, let feedLoop, feedLoop.audioPlan?.isPassthrough == boost.isOn else { return }
        let time = synchronizer.currentTime()
        synchronizer.setRate(0, time: time)
        feedLoop.replanAudio(at: time) { [weak self] in self?.audioSwitched(at: time) }
    }

    public func setRate(_ rate: Double) {
        self.rate = Float(rate)
        if isPlaying { synchronizer.rate = self.rate }
    }

    public func setVideoGravity(_ gravity: AVLayerVideoGravity) {
        displayLayer.videoGravity = gravity
    }

    public func close() {
        timer?.invalidate()
        clockStart?.cancel()
        audioOutputObserver.map(NotificationCenter.default.removeObserver)
        loadGeneration += 1
        stopFeeding()
        synchronizer.rate = 0
    }

    private func setPlaying(_ playing: Bool) {
        guard feedLoop != nil, playing != isPlaying else { return }
        isPlaying = playing
        synchronizer.rate = playing ? rate : 0
    }

    private func observeAudioOutput() {
        audioOutputObserver = NotificationCenter.default.addObserver(
            forName: .AVSampleBufferAudioRendererOutputConfigurationDidChange,
            object: audioRenderer,
            queue: .main
        ) { [weak self] _ in
            MainActor.assumeIsolated { self?.audioOutputChanged() }
        }
    }

    private func audioOutputChanged() {
        guard feedLoop != nil else { return }
        seek(to: synchronizer.currentTime().seconds)
    }

    private func observeTime() {
        timeObserver = synchronizer.addPeriodicTimeObserver(forInterval: CMTime(value: 1, timescale: 4), queue: .main) { [weak self] time in
            MainActor.assumeIsolated { self?.currentTime = time.seconds }
        }
    }

    private func load(_ input: MediaInput, forcedBaseLayerReason: String?, at time: CMTime) {
        stopFeeding()
        healthMonitor.resetBaseline()
        loadGeneration += 1
        isLoading = true
        let generation = loadGeneration
        let audioStreamIndex = audioStreamIndex
        let subtitleStreamIndex = subtitleStreamIndex
        let boost = boost
        Task.detached(priority: .userInitiated) {
            let result = Result {
                try PreparedMedia(input: input, audioStreamIndex: audioStreamIndex, subtitleStreamIndex: subtitleStreamIndex,
                                  forcedBaseLayerReason: forcedBaseLayerReason, boost: boost, startingAt: time)
            }
            await self.start(result, fileName: input.displayName, generation: generation, at: time)
        }
    }

    private func start(_ result: Result<PreparedMedia, Error>, fileName: String, generation: Int, at time: CMTime) {
        guard generation == loadGeneration else { return }
        do {
            let media = try result.get()
            self.media = media
            diagnostics = PlaybackDiagnostics(fileName: fileName, media: media)
            duration = media.demuxer.duration
            audioStreamIndex = media.demuxer.audioStreamIndex

            imageSubtitles.reset()
            let loop = FeedLoop(media: media, startTime: time, audioOffset: audioOffset, imageSubtitles: imageSubtitles,
                                videoRenderer: displayLayer.sampleBufferRenderer, audioRenderer: audioRenderer,
                                clock: { [synchronizer] in synchronizer.currentTime() })
            feedLoop = loop
            loop.start()
            currentTime = time.seconds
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
            await self?.waitForRenderers(at: time)
            guard let self, !Task.isCancelled else { return }
            synchronizer.setRate(isPlaying ? rate : 0, time: time)
            isLoading = false
            media?.demuxer.startDownloadingAhead()
        }
    }

    private func waitForRenderers(at time: CMTime) async {
        let deadline = ContinuousClock.now + Self.readinessTimeout
        while !renderersHaveEnoughData(at: time), ContinuousClock.now < deadline, !Task.isCancelled {
            try? await Task.sleep(for: Self.readinessPollInterval)
        }
    }

    private func renderersHaveEnoughData(at time: CMTime) -> Bool {
        if feedLoop?.videoQueued(beyond: time + Self.resumeMargin) == true { return true }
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

    private func tick() {
        diagnostics.update(network: media?.demuxer.network)
        updateTransfer()
        waitIfVideoRanDry()
        resumeDecodingIfInterrupted()
        fallBackToBaseLayerIfRendererFailed()
        healthMonitor.checkFrames { [weak self] frames, isUndecodable in
            self?.framesChecked(frames, isUndecodable: isUndecodable)
        }
    }

    private func updateTransfer() {
        guard let demuxer = media?.demuxer else { return }
        let downloaded = demuxer.downloadedBytes
        downloadBytesPerSecond = lastDownloadedBytes.map { Double(max(downloaded - $0, 0)) }
        lastDownloadedBytes = downloaded
        bufferedTime = max(demuxer.bufferedSeconds, currentTime)
    }

    private func waitIfVideoRanDry() {
        let time = synchronizer.currentTime()
        guard let feedLoop, isPlaying, !isLoading, !feedLoop.videoQueued(beyond: time + Self.dryMargin) else { return }
        synchronizer.setRate(0, time: time)
        isLoading = true
        startClock(at: time)
    }

    private func resumeDecodingIfInterrupted() {
        guard feedLoop != nil, displayLayer.sampleBufferRenderer.requiresFlushToResumeDecoding else { return }
        seek(to: currentTime)
    }

    private func fallBackToBaseLayerIfRendererFailed() {
        guard let failure = healthMonitor.rendererFailure, canFallBackToBaseLayer else { return }
        fallBackToBaseLayer(reason: "DV renderer failed: \(failure)")
    }

    private func framesChecked(_ frames: FrameCounts, isUndecodable: Bool) {
        diagnostics.update(frames: frames)
        guard isUndecodable, feedLoop != nil else { return }
        if canFallBackToBaseLayer {
            fallBackToBaseLayer(reason: "Dolby Vision frames failed to decode")
        } else {
            stop(with: "This file's video can't be decoded")
        }
    }

    private var canFallBackToBaseLayer: Bool {
        media?.videoPlan.dolbyVisionOut != nil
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
}
