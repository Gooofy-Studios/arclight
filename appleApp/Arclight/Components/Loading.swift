import SwiftUI

struct ArtworkPlaceholder: View {
    var isMissing = false

    private static var markShare: CGFloat { 0.28 }
    private static var largestMark: CGFloat { 56 }
    private static var markOpacity: Double { 0.35 }
    private static var labelRoom: CGSize { CGSize(width: 96, height: 60) }

    @Environment(\.theme) private var theme

    var body: some View {
        GeometryReader { proxy in
            let markHeight = min(min(proxy.size.width, proxy.size.height) * Self.markShare, Self.largestMark)
            ArclightMark(height: markHeight)
                .opacity(Self.markOpacity)
                .idleTear()
                .overlay(alignment: .top) {
                    if isMissing, fitsLabel(proxy.size) { label.padding(.top, markHeight + Space.xxs) }
                }
                .frame(width: proxy.size.width, height: proxy.size.height)
        }
        .background(theme.colors.surface)
    }

    private var label: some View {
        Text("No artwork")
            .textStyle(.caption)
            .foregroundStyle(theme.colors.muted)
            .fixedSize()
    }

    private func fitsLabel(_ size: CGSize) -> Bool {
        size.width >= Self.labelRoom.width && size.height >= Self.labelRoom.height
    }
}

struct LoadingPosters: View {
    private static var count: Int { 4 }
    private static var width: CGFloat { 132 }

    var body: some View {
        HStack(alignment: .top, spacing: Space.s) {
            ForEach(0..<Self.count, id: \.self) { _ in
                LoadingPoster(width: Self.width)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, Space.l)
        .frame(minWidth: 0, maxWidth: .infinity, alignment: .leading)
        .accessibilityElement()
        .accessibilityLabel("Loading")
    }
}

private struct LoadingPoster: View {
    let width: CGFloat
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            ArtworkPlaceholder()
                .aspectRatio(posterRatio, contentMode: .fit)
                .clipShape(.rect(cornerRadius: Radius.m))
                .padding(.bottom, 4)
            Capsule().fill(theme.colors.raised).frame(width: width * 0.7, height: 9)
            Capsule().fill(theme.colors.raised).frame(width: width * 0.45, height: 7)
        }
        .frame(width: width)
    }
}

struct LoadingDial: View {
    var tint: Color?

    var body: some View {
        SweepingDial(count: 18, tint: tint)
            .frame(width: 170)
            .frame(maxWidth: .infinity)
            .accessibilityElement()
            .accessibilityLabel("Loading")
    }
}

struct InlineDial: View {
    var tint: Color?

    var body: some View {
        SweepingDial(count: 7, tint: tint, scale: 0.6).frame(width: 30).accessibilityHidden(true)
    }
}

struct SweepingDial: View {
    let count: Int
    var tint: Color?
    var scale: CGFloat = 1
    @State private var needle = 0.0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        TuningDial(count: count, needle: needle, tint: tint, scale: scale).onAppear(perform: sweep)
    }

    private func sweep() {
        let last = Double(count - 1)
        guard !reducesMotion else {
            needle = last / 2
            return
        }
        withAnimation(.easeInOut(duration: 1.8).repeatForever(autoreverses: true)) { needle = last }
    }
}
