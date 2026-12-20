import CFFmpeg
import AVFoundation

final class FeedLoop {
    private static let packetsPerTurn = 24
    private static let lateTolerance = CMTime(value: 1, timescale: 10)

    private let queue = DispatchQueue(label: "studio.gooofy.arclight.feed")
    private let demuxer: Demuxer
    private let videoPlan: VideoPlan
    private let boost: VolumeBoost
    private(set) var audioPlan: AudioPlan?
    private var subtitleDecoder: ImageSubtitleDecoder?
    private let imageSubtitles: ImageSubtitleTrack
    private let videoRenderer: AVSampleBufferVideoRenderer
    private let audioRenderer: AVSampleBufferAudioRenderer

    private var pendingVideo: [MediaPacket] = []
    private var pendingAudio: [MediaPacket] = []
    private var hideBefore: CMTime
    private var audioOffset: CMTime
    private let clock: () -> CMTime
    private let progressLock = NSLock()
    private var reachedEnd = false
    private var lastQueuedVideo = CMTime.invalid

    init(media: PreparedMedia, startTime: CMTime, audioOffset: CMTime, imageSubtitles: ImageSubtitleTrack,
         videoRenderer: AVSampleBufferVideoRenderer, audioRenderer: AVSampleBufferAudioRenderer, clock: @escaping () -> CMTime) {
        hideBefore = startTime
        self.clock = clock
        self.audioOffset = audioOffset
        demuxer = media.demuxer
        videoPlan = media.videoPlan
        boost = media.boost
        audioPlan = media.audioPlan
        subtitleDecoder = media.subtitleDecoder
        self.imageSubtitles = imageSubtitles
        self.videoRenderer = videoRenderer
        self.audioRenderer = audioRenderer
    }

    func start() {
        videoRenderer.requestMediaDataWhenReady(on: queue) { [weak self] in self?.feedVideo() }
        guard audioPlan != nil else { return }
        audioRenderer.requestMediaDataWhenReady(on: queue) { [weak self] in self?.feedAudio() }
    }

    func stop() {
        videoRenderer.stopRequestingMediaData()
        audioRenderer.stopRequestingMediaData()
    }

    func seek(to time: CMTime, completion: @escaping () -> Void) {
        reposition(to: time, completion: completion)
    }

    func switchAudio(to streamIndex: Int, at time: CMTime, completion: @escaping () -> Void) {
        reposition(to: time, completion: completion) { [self] in
            demuxer.selectAudio(streamIndex: streamIndex)
            audioPlan = AudioPlan.make(for: demuxer, boost: boost)
        }
    }

    func replanAudio(at time: CMTime, completion: @escaping () -> Void) {
        reposition(to: time, completion: completion) { [self] in
            audioPlan = AudioPlan.make(for: demuxer, boost: boost)
        }
    }

    func switchSubtitle(to streamIndex: Int, at time: CMTime, completion: @escaping () -> Void) {
        reposition(to: time, completion: completion) { [self] in
            demuxer.selectSubtitle(streamIndex: streamIndex)
            subtitleDecoder = ImageSubtitleDecoder.make(for: demuxer)
        }
    }

    func shiftAudio(by offset: CMTime, at time: CMTime, completion: @escaping () -> Void) {
        reposition(to: time, completion: completion) { [self] in audioOffset = offset }
    }

    func disableSubtitles() {
        queue.async { [self] in
            demuxer.selectSubtitle(streamIndex: nil)
            subtitleDecoder = nil
            imageSubtitles.reset()
        }
    }

    private func reposition(to time: CMTime, completion: @escaping () -> Void, reconfigure: @escaping () -> Void = {}) {
        stop()
        queue.async { [self] in
            videoRenderer.flush()
            audioRenderer.flush()
            pendingVideo.removeAll()
            pendingAudio.removeAll()
            if case .decode(let decoder) = audioPlan { decoder.flush() }
            subtitleDecoder?.flush()
            imageSubtitles.reset()
            reconfigure()
            demuxer.seek(to: time.seconds)
            hideBefore = time
            updateProgress(queued: .invalid, reachedEnd: false)
            start()
            DispatchQueue.main.async(execute: completion)
        }
    }

    private func feedVideo() {
        for _ in 0..<Self.packetsPerTurn where videoRenderer.isReadyForMoreMediaData {
            guard let packet = nextPacket(.video) else {
                updateProgress(queued: lastQueuedVideo, reachedEnd: true)
                videoRenderer.stopRequestingMediaData()
                return
            }
            let data = videoPlan.converter?.convert(packet.data) ?? packet.data
            let hidden = packet.pts.isValid && (packet.pts < hideBefore || isLate(packet.pts))
            if let buffer = SampleBufferFactory.video(data, packet: packet, format: videoPlan.formatDescription, hidden: hidden) {
                videoRenderer.enqueue(buffer)
                if packet.pts.isValid { updateProgress(queued: packet.pts, reachedEnd: false) }
            }
        }
    }

    func videoQueued(beyond time: CMTime) -> Bool {
        progressLock.withLock { reachedEnd || (lastQueuedVideo.isValid && lastQueuedVideo >= time) }
    }

    private func updateProgress(queued: CMTime, reachedEnd: Bool) {
        progressLock.withLock {
            lastQueuedVideo = queued.isValid && lastQueuedVideo.isValid ? max(lastQueuedVideo, queued) : queued
            self.reachedEnd = reachedEnd
        }
    }

    private func isLate(_ time: CMTime) -> Bool {
        time < clock() - Self.lateTolerance
    }

    private func feedAudio() {
        guard let audioPlan else { return }
        for _ in 0..<Self.packetsPerTurn where audioRenderer.isReadyForMoreMediaData {
            guard let packet = nextPacket(.audio) else {
                audioRenderer.stopRequestingMediaData()
                return
            }
            let end = packet.duration.isValid ? packet.pts + packet.duration : packet.pts
            guard end >= hideBefore else { continue }
            audioBuffers(packet.shifted(by: audioOffset), plan: audioPlan).forEach(audioRenderer.enqueue)
        }
    }

    private func audioBuffers(_ packet: MediaPacket, plan: AudioPlan) -> [CMSampleBuffer] {
        switch plan {
        case .passthrough(let format): SampleBufferFactory.audio(packet, format: format).map { [$0] } ?? []
        case .decode(let decoder): decoder.decode(packet)
        }
    }

    private func nextPacket(_ kind: MediaPacket.Kind) -> MediaPacket? {
        if let packet = popPending(kind) { return packet }
        while let packet = demuxer.readPacket() {
            if packet.kind == kind { return packet }
            if packet.kind == .subtitle {
                subtitleDecoder?.decode(packet).map(imageSubtitles.add)
            } else {
                appendPending(packet)
            }
        }
        return nil
    }

    private func popPending(_ kind: MediaPacket.Kind) -> MediaPacket? {
        switch kind {
        case .video: pendingVideo.isEmpty ? nil : pendingVideo.removeFirst()
        case .audio: pendingAudio.isEmpty ? nil : pendingAudio.removeFirst()
        case .subtitle: nil
        }
    }

    private func appendPending(_ packet: MediaPacket) {
        switch packet.kind {
        case .video: pendingVideo.append(packet)
        case .audio: if audioPlan != nil { pendingAudio.append(packet) }
        case .subtitle: break
        }
    }
}
