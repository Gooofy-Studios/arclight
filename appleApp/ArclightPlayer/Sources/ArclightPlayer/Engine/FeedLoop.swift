import CFFmpeg
import AVFoundation

final class FeedLoop {
    private let queue = DispatchQueue(label: "dvspike.feed")
    private let demuxer: Demuxer
    private let videoPlan: VideoPlan
    private let audioFormat: CMAudioFormatDescription?
    private let videoRenderer: AVSampleBufferVideoRenderer
    private let audioRenderer: AVSampleBufferAudioRenderer

    private var pendingVideo: [MediaPacket] = []
    private var pendingAudio: [MediaPacket] = []
    private var hideBefore = CMTime.zero

    init(demuxer: Demuxer, videoPlan: VideoPlan, audioFormat: CMAudioFormatDescription?,
         videoRenderer: AVSampleBufferVideoRenderer, audioRenderer: AVSampleBufferAudioRenderer) {
        self.demuxer = demuxer
        self.videoPlan = videoPlan
        self.audioFormat = audioFormat
        self.videoRenderer = videoRenderer
        self.audioRenderer = audioRenderer
    }

    var converterStats: ProfileSevenConverter.Stats? {
        queue.sync { videoPlan.converter?.stats }
    }

    func start() {
        videoRenderer.requestMediaDataWhenReady(on: queue) { [weak self] in self?.feedVideo() }
        guard audioFormat != nil else { return }
        audioRenderer.requestMediaDataWhenReady(on: queue) { [weak self] in self?.feedAudio() }
    }

    func stop() {
        videoRenderer.stopRequestingMediaData()
        audioRenderer.stopRequestingMediaData()
    }

    func seek(to time: CMTime, completion: @escaping () -> Void) {
        stop()
        queue.async { [self] in
            videoRenderer.flush()
            audioRenderer.flush()
            pendingVideo.removeAll()
            pendingAudio.removeAll()
            demuxer.seek(to: time.seconds)
            hideBefore = time
            start()
            DispatchQueue.main.async(execute: completion)
        }
    }

    private func feedVideo() {
        while videoRenderer.isReadyForMoreMediaData {
            guard let packet = nextPacket(.video) else {
                videoRenderer.stopRequestingMediaData()
                return
            }
            let data = videoPlan.converter?.convert(packet.data) ?? packet.data
            let hidden = packet.pts.isValid && packet.pts < hideBefore
            if let buffer = SampleBufferFactory.video(data, packet: packet, format: videoPlan.formatDescription, hidden: hidden) {
                videoRenderer.enqueue(buffer)
            }
        }
    }

    private func feedAudio() {
        guard let audioFormat else { return }
        while audioRenderer.isReadyForMoreMediaData {
            guard let packet = nextPacket(.audio) else {
                audioRenderer.stopRequestingMediaData()
                return
            }
            let end = packet.duration.isValid ? packet.pts + packet.duration : packet.pts
            guard end >= hideBefore else { continue }
            if let buffer = SampleBufferFactory.audio(packet, format: audioFormat) {
                audioRenderer.enqueue(buffer)
            }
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
        case .audio: if audioFormat != nil { pendingAudio.append(packet) }
        }
    }
}
