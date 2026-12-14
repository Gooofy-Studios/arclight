import AVKit

final class DirectPictureInPictureDelegate: NSObject, AVPictureInPictureSampleBufferPlaybackDelegate {
    private weak var engine: DirectPlaybackEngine?

    init(engine: DirectPlaybackEngine) {
        self.engine = engine
    }

    func pictureInPictureController(_ controller: AVPictureInPictureController, setPlaying playing: Bool) {
        MainActor.assumeIsolated { playing ? engine?.play() : engine?.pause() }
    }

    func pictureInPictureControllerTimeRangeForPlayback(_ controller: AVPictureInPictureController) -> CMTimeRange {
        MainActor.assumeIsolated {
            CMTimeRange(start: .zero, duration: CMTime(seconds: engine?.duration ?? 0, preferredTimescale: 600))
        }
    }

    func pictureInPictureControllerIsPlaybackPaused(_ controller: AVPictureInPictureController) -> Bool {
        MainActor.assumeIsolated { !(engine?.isPlaying ?? false) }
    }

    func pictureInPictureController(_ controller: AVPictureInPictureController, didTransitionToRenderSize newRenderSize: CMVideoDimensions) {}

    func pictureInPictureController(_ controller: AVPictureInPictureController, skipByInterval skipInterval: CMTime) async {
        await MainActor.run {
            guard let engine else { return }
            engine.seek(to: engine.currentTime + skipInterval.seconds)
        }
    }
}
