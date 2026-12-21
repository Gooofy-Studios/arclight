import SwiftUI

extension View {
    func fadesUnderBackBar() -> some View {
        mask { TopFade(barHeight: backBarHeight, clearShare: 0.5) }
    }

    func fadesUnderStatusBar() -> some View {
        modifier(StatusBarFade())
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

private struct StatusBarFade: ViewModifier {
    @State private var strength = 0.0
    @Environment(\.windowLayout) private var layout

    func body(content: Content) -> some View {
        content
            .onScrollGeometryChange(for: Double.self, of: { statusBarFadeStrength(scrolledBy: $0.contentOffset.y + $0.contentInsets.top) }) { strength = $1 }
            .mask {
                VStack(spacing: 0) {
                    LinearGradient(stops: [.init(color: .black.opacity(1 - strength), location: 0.75), .init(color: .black, location: 1)], startPoint: .top, endPoint: .bottom)
                        .frame(height: layout.safeArea.top + Space.s)
                    Color.black
                }
                .ignoresSafeArea()
            }
    }
}

nonisolated private func statusBarFadeStrength(scrolledBy offset: CGFloat) -> Double {
    let progress = min(max(offset / statusBarFadeDistance, 0), 1)
    return (progress * 20).rounded() / 20
}

nonisolated private let statusBarFadeDistance: CGFloat = 80
