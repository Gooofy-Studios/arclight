import AVFoundation
import SwiftUI

struct VideoLayerView: UIViewRepresentable {
    let layer: AVSampleBufferDisplayLayer

    func makeUIView(context: Context) -> HostView {
        HostView(videoLayer: layer)
    }

    func updateUIView(_ view: HostView, context: Context) {}

    final class HostView: UIView {
        private let videoLayer: AVSampleBufferDisplayLayer

        init(videoLayer: AVSampleBufferDisplayLayer) {
            self.videoLayer = videoLayer
            super.init(frame: .zero)
            layer.addSublayer(videoLayer)
        }

        required init?(coder: NSCoder) { fatalError() }

        override func layoutSubviews() {
            super.layoutSubviews()
            videoLayer.frame = bounds
        }
    }
}
