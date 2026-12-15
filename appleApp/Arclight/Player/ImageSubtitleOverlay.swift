import AVFoundation
import ArclightPlayer
import SwiftUI

struct ImageSubtitleOverlay: View {
    private static var refreshInterval: TimeInterval { 0.1 }

    @ObservedObject var engine: DirectPlaybackEngine

    var body: some View {
        TimelineView(.periodic(from: .now, by: Self.refreshInterval)) { _ in
            let subtitle = engine.imageSubtitles.subtitle(at: engine.playbackTime)
            Canvas { context, size in
                guard let subtitle else { return }
                draw(subtitle, in: &context, size: size)
            }
        }
        .allowsHitTesting(false)
    }

    private func draw(_ subtitle: ImageSubtitle, in context: inout GraphicsContext, size: CGSize) {
        let frame = AVMakeRect(aspectRatio: subtitle.canvas, insideRect: CGRect(origin: .zero, size: size))
        let scale = frame.width / max(subtitle.canvas.width, 1)
        for bitmap in subtitle.bitmaps {
            let rect = CGRect(
                x: frame.minX + bitmap.rect.minX * scale,
                y: frame.minY + bitmap.rect.minY * scale,
                width: bitmap.rect.width * scale,
                height: bitmap.rect.height * scale
            )
            context.draw(Image(decorative: bitmap.image, scale: 1), in: rect)
        }
    }
}
