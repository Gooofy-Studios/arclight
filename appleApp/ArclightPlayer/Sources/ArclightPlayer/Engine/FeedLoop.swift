import CFFmpeg
import AVFoundation

final class FeedLoop {
    private static let packetsPerTurn = 24

    private let queue = DispatchQueue(label: "dvspike.feed")
    private let demuxer: Demuxer
    private let videoPlan: VideoPlan
    private(set) var audioPlan: AudioPlan?
    private let videoRenderer: AVSampleBufferVideoRenderer
    private let audioRenderer: AVSampleBufferAudioRenderer

    private var pendingVideo: [MediaPacket] = []
    private var pendingAudio: [MediaPacket] = []
    private var hideBefore: CMTime
    private let statsLock = NSLock()
    private var latestConverterStats: ProfileSevenConverter.Stats?

    init(demuxer: Demuxer, videoPlan: VideoPlan, audioPlan: AudioPlan?, startTime: CMTime,
         videoRenderer: AVSampleBufferVideoRenderer, audioRenderer: AVSampleBufferAudioRenderer) {
        hideBefore = startTime
        self.demuxer = demuxer
        self.videoPlan = videoPlan
        self.audioPlan = audioPlan
        self.videoRenderer = videoRenderer
        self.audioRenderer = audioRenderer
    }

    var converterStats: ProfileSevenConverter.Stats? {
        statsLock.withLock { latestConverterStats }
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
            audioPlan = AudioPlan.make(for: demuxer)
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
            reconfigure()
            demuxer.seek(to: time.seconds)
            hideBefore = time
            start()
            DispatchQueue.main.async(execute: completion)
        }
    }

    private func feedVideo() {
        for _ in 0..<Self.packetsPerTurn where videoRenderer.isReadyForMoreMediaData {
            guard let packet = nextPacket(.video) else {
                videoRenderer.stopRequestingMediaData()
                return
            }
            let data = videoPlan.converter?.convert(packet.data) ?? packet.data
            publishConverterStats()
            let hidden = packet.pts.isValid && packet.pts < hideBefore
            if let buffer = SampleBufferFactory.video(data, packet: packet, format: videoPlan.formatDescription, hidden: hidden) {
                videoRenderer.enqueue(buffer)
            }
        }
    }

    private func publishConverterStats() {
        guard let stats = videoPlan.converter?.stats else { return }
        statsLock.withLock { latestConverterStats = stats }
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
            audioBuffers(packet, plan: audioPlan).forEach(audioRenderer.enqueue)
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
            appendPending(packet)
        }
        return nil
    }

    private func popPending(_ kind: MediaPacket.Kind) -> MediaPacket? {
        switch kind {
        case .video: pendingVideo.isEmpty ? nil : pendingVideo.removeFirst()
        case .audio: pendingAudio.isEmpty ? nil : pendingAudio.removeFirst()
        }
    }

    private func appendPending(_ packet: MediaPacket) {
        switch packet.kind {
        case .video: pendingVideo.append(packet)
        case .audio: if audioPlan != nil { pendingAudio.append(packet) }
        }
    }
}


