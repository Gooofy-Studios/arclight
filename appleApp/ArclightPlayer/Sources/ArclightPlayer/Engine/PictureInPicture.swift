import AVKit
import Combine

@MainActor
public final class PictureInPicture: NSObject, ObservableObject {
    @Published public private(set) var isActive = false

    private let controller: AVPictureInPictureController
    private var onStarting: (() -> Void)?

    public init(source: AVPictureInPictureController.ContentSource) {
        controller = AVPictureInPictureController(contentSource: source)
        super.init()
        controller.canStartPictureInPictureAutomaticallyFromInline = true
        controller.delegate = self
    }

    public func playbackChanged() {
        controller.invalidatePlaybackState()
    }

    public func toggle(onStarting: @escaping () -> Void = {}) {
        if controller.isPictureInPictureActive {
            controller.stopPictureInPicture()
        } else {
            self.onStarting = onStarting
            controller.startPictureInPicture()
        }
    }

    public func stop() {
        controller.stopPictureInPicture()
    }
}

extension PictureInPicture: AVPictureInPictureControllerDelegate {
    public nonisolated func pictureInPictureControllerWillStartPictureInPicture(_ controller: AVPictureInPictureController) {
        MainActor.assumeIsolated {
            isActive = true
            onStarting?()
            onStarting = nil
        }
    }

    public nonisolated func pictureInPictureControllerDidStopPictureInPicture(_ controller: AVPictureInPictureController) {
        MainActor.assumeIsolated { isActive = false }
    }

    public nonisolated func pictureInPictureController(
        _ controller: AVPictureInPictureController,
        failedToStartPictureInPictureWithError error: Error
    ) {
        MainActor.assumeIsolated {
            isActive = false
            onStarting = nil
        }
    }

    public nonisolated func pictureInPictureController(
        _ controller: AVPictureInPictureController,
        restoreUserInterfaceForPictureInPictureStopWithCompletionHandler completionHandler: @escaping (Bool) -> Void
    ) {
        completionHandler(true)
    }
}
