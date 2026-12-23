import SwiftUI

extension View {
    func fadesUnderBackBar() -> some View {
        mask { TopFade(barHeight: backBarHeight, clearShare: 0.5) }
    }

    func shadesStatusBar() -> some View {
        modifier(StatusBarShade())
    }

    func fadesTopEdge() -> some View {
        mask {
            VStack(spacing: 0) {
                LinearGradient(colors: [.clear, .black], startPoint: .top, endPoint: .bottom).frame(height: Space.xs)
                Color.black
            }
            .ignoresSafeArea(edges: [.horizontal, .bottom])
        }
    }
}

let backBarHeight = Space.xs + Control.iconButton + Space.s

private struct TopFade: View {
    let barHeight: CGFloat
    let clearShare: CGFloat

    var body: some View {
        VStack(spacing: 0) {
            LinearGradient(stops: [.init(color: .clear, location: clearShare), .init(color: .black, location: 1)], startPoint: .top, endPoint: .bottom)
                .frame(height: barHeight)
            Color.black.ignoresSafeArea(edges: [.horizontal, .bottom])
        }
    }
}

private struct StatusBarShade: ViewModifier {
    private static var reach: CGFloat { 1.6 }
    private static var darkness: Double { 0.8 }
    private static var heldUntil: Double { 0.45 }

    @State private var strength = 0.0
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    func body(content: Content) -> some View {
        content
            .onScrollGeometryChange(for: Double.self, of: { statusBarShadeStrength(scrolledBy: $0.contentOffset.y + $0.contentInsets.top) }) { strength = $1 }
            .overlay(alignment: .top) {
                LinearGradient(stops: stops, startPoint: .top, endPoint: .bottom)
                    .frame(height: layout.safeArea.top * Self.reach)
                    .opacity(strength)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
            }
    }

    private var stops: [Gradient.Stop] {
        let shade = theme.colors.bg.opacity(Self.darkness)
        return [.init(color: shade, location: 0), .init(color: shade, location: Self.heldUntil), .init(color: theme.colors.bg.opacity(0), location: 1)]
    }
}

nonisolated private func statusBarShadeStrength(scrolledBy offset: CGFloat) -> Double {
    let progress = min(max(offset / statusBarShadeDistance, 0), 1)
    return (progress * 20).rounded() / 20
}

nonisolated private let statusBarShadeDistance: CGFloat = 80
