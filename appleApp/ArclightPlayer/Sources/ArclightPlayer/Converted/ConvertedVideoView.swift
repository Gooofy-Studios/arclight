import SwiftUI

public struct ConvertedVideoView: UIViewRepresentable {
    private let engine: ConvertedPlaybackEngine

    public init(engine: ConvertedPlaybackEngine) {
        self.engine = engine
    }

    public func makeUIView(context: Context) -> VideoLayerHostView {
        VideoLayerHostView(videoLayer: engine.playerLayer)
    }

    public func updateUIView(_ view: VideoLayerHostView, context: Context) {}
}
