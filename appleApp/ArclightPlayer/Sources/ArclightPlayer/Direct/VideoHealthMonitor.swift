import AVFoundation

struct FrameCounts {
    let total: Int
    let dropped: Int
    let corrupted: Int
    let delay: Double
}

@MainActor
final class VideoHealthMonitor {
    private static let undecodableFrameThreshold = 48

    private let renderer: AVSampleBufferVideoRenderer
    private var baseline: (total: Int, corrupted: Int)?

    init(renderer: AVSampleBufferVideoRenderer) {
        self.renderer = renderer
    }

    var rendererFailure: String? {
        guard renderer.status == .failed else { return nil }
        return renderer.error?.localizedDescription ?? "unknown"
    }

    func resetBaseline() {
        baseline = nil
        guard #available(iOS 18.0, *) else { return }
        renderer.loadVideoPerformanceMetrics { [weak self] metrics in
            let baseline = (total: metrics?.totalNumberOfFrames ?? 0, corrupted: metrics?.numberOfCorruptedFrames ?? 0)
            DispatchQueue.main.async { self?.baseline = baseline }
        }
    }

    func checkFrames(_ handler: @escaping @MainActor (_ frames: FrameCounts, _ isUndecodable: Bool) -> Void) {
        guard #available(iOS 18.0, *) else { return }
        renderer.loadVideoPerformanceMetrics { [weak self] metrics in
            guard let metrics else { return }
            let frames = FrameCounts(
                total: metrics.totalNumberOfFrames,
                dropped: metrics.numberOfDroppedFrames,
                corrupted: metrics.numberOfCorruptedFrames,
                delay: metrics.totalAccumulatedFrameDelay
            )
            DispatchQueue.main.async {
                guard let self else { return }
                handler(frames, self.isUndecodable(frames))
            }
        }
    }

    private func isUndecodable(_ frames: FrameCounts) -> Bool {
        guard let baseline else { return false }
        let total = frames.total - baseline.total
        let corrupted = frames.corrupted - baseline.corrupted
        return corrupted >= Self.undecodableFrameThreshold && corrupted * 10 >= total * 9
    }
}
