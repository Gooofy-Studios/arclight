import SwiftUI

struct StaticPlaceholder: View {
    var seed: UInt32 = 5
    @Environment(\.theme) private var theme

    var body: some View {
        theme.colors.surface.overlay { StaticTexture(density: 0.6, alpha: 0.45, seed: seed) }
    }
}

struct LoadingPosters: View {
    private static var count: Int { 4 }
    private static var width: CGFloat { 132 }

    var body: some View {
        HStack(alignment: .top, spacing: Space.s) {
            ForEach(0..<Self.count, id: \.self) { index in
                LoadingPoster(width: Self.width, seed: UInt32(index + 5))
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, Space.l)
    }
}

private struct LoadingPoster: View {
    let width: CGFloat
    let seed: UInt32
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            StaticPlaceholder(seed: seed)
                .aspectRatio(posterRatio, contentMode: .fit)
                .clipShape(.rect(cornerRadius: Radius.m))
                .padding(.bottom, 4)
            Capsule().fill(theme.colors.raised).frame(width: width * 0.7, height: 9)
            Capsule().fill(theme.colors.raised).frame(width: width * 0.45, height: 7)
        }
        .frame(width: width)
    }
}

struct SweepingDial: View {
    let count: Int
    @State private var needle = 0.0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        TuningDial(count: count, needle: needle).onAppear(perform: sweep)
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
