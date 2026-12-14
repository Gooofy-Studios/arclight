import AVFoundation
import SwiftUI

public struct ConvertedVideoView: UIViewRepresentable {
    private let engine: ConvertedPlaybackEngine

    public init(engine: ConvertedPlaybackEngine) {
        self.engine = engine
    }

    public func makeUIView(context: Context) -> HostView {
        let view = HostView()
        view.playerLayer.player = engine.player
        view.playerLayer.videoGravity = .resizeAspect
        return view
    }

    public func updateUIView(_ view: HostView, context: Context) {}

    public final class HostView: UIView {
        public override class var layerClass: AnyClass { AVPlayerLayer.self }
        var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
    }
}
