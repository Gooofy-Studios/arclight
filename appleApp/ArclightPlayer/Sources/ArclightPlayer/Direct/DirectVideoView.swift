import SwiftUI

public struct DirectVideoView: UIViewRepresentable {
    private let engine: DirectPlaybackEngine

    public init(engine: DirectPlaybackEngine) {
        self.engine = engine
    }

    public func makeUIView(context: Context) -> VideoLayerHostView {
        VideoLayerHostView(videoLayer: engine.displayLayer)
    }

    public func updateUIView(_ view: VideoLayerHostView, context: Context) {}
}

public final class VideoLayerHostView: UIView {
    private let videoLayer: CALayer

    init(videoLayer: CALayer) {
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
