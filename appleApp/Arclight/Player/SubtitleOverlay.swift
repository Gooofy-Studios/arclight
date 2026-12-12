import ArclightPlayer
import Shared
import SwiftUI

struct SubtitleOverlay<Engine: PlaybackEngine>: View {
    private static var refreshInterval: TimeInterval { 0.1 }

    let subtitles: SubtitleState
    let engine: Engine
    let bottomInset: CGFloat

    var body: some View {
        TimelineView(.periodic(from: .now, by: Self.refreshInterval)) { _ in
            caption(subtitles.textAt(seconds: engine.playbackTime))
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                .padding(.horizontal)
                .padding(.bottom, bottomInset)
        }
        .allowsHitTesting(false)
    }

    @ViewBuilder
    private func caption(_ text: String?) -> some View {
        if let text {
            Text(text)
                .font(.title3.weight(.semibold))
                .multilineTextAlignment(.center)
                .foregroundStyle(.white)
                .shadow(color: .black, radius: 2)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(.black.opacity(0.5), in: .rect(cornerRadius: 6))
        }
    }
}
