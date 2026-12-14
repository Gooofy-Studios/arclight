import AVFoundation
import SwiftUI

public struct DirectVideoView: UIViewRepresentable {
    private let engine: DirectPlaybackEngine

    public init(engine: DirectPlaybackEngine) {
        self.engine = engine
    }

    public func makeUIView(context: Context) -> HostView {
        HostView(videoLayer: engine.displayLayer)
    }

    public func updateUIView(_ view: HostView, context: Context) {}

    public final class HostView: UIView {
        private let videoLayer: AVSampleBufferDisplayLayer

        init(videoLayer: AVSampleBufferDisplayLayer) {
            self.videoLayer = videoLayer
            super.init(frame: .zero)
            layer.addSublayer(videoLayer)
        }

        required init?(coder: NSCoder) { fatalError() }

        public override func layoutSubviews() {
            super.layoutSubviews()
            videoLayer.frame = bounds
        }
    }
}
