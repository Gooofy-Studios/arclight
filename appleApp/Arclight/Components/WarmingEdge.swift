import SwiftUI

struct WarmingEdge: View {
    private static var warmUp: Duration { .milliseconds(250) }
    private static var coolDown: Double { 0.7 }
    private static var lineWidth: CGFloat { 1.5 }

    let radius: CGFloat
    @State private var isLit = true
    @Environment(\.theme) private var theme
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        let edge = TopEdge(radius: radius, inset: Self.lineWidth / 2)
        let tail = edge.length
        edge
            .stroke(fade, lineWidth: Self.lineWidth)
            .shadow(color: theme.colors.accentBright, radius: 6)
            .frame(height: tail)
            .opacity(isLit && !reducesMotion ? 1 : 0)
            .allowsHitTesting(false)
            .task {
                try? await Task.sleep(for: Self.warmUp)
                withAnimation(.easeOut(duration: Self.coolDown)) { isLit = false }
            }
    }

    private var fade: LinearGradient {
        LinearGradient(
            stops: [
                .init(color: theme.colors.accentBright, location: 0),
                .init(color: theme.colors.accentBright, location: 1 / TopEdge.tailShare),
                .init(color: theme.colors.accentBright.opacity(0), location: 1),
            ],
            startPoint: .top,
            endPoint: .bottom
        )
    }
}

private nonisolated struct TopEdge: Shape {
    static let tailShare: CGFloat = 1.8

    let radius: CGFloat
    let inset: CGFloat

    var length: CGFloat { radius * Self.tailShare }

    func path(in rect: CGRect) -> Path {
        let left = rect.minX + inset
        let right = rect.maxX - inset
        let top = rect.minY + inset
        return Path { path in
            path.move(to: CGPoint(x: left, y: top + length))
            path.addLine(to: CGPoint(x: left, y: top + radius))
            path.addArc(center: CGPoint(x: left + radius, y: top + radius), radius: radius, startAngle: .degrees(180), endAngle: .degrees(270), clockwise: false)
            path.addLine(to: CGPoint(x: right - radius, y: top))
            path.addArc(center: CGPoint(x: right - radius, y: top + radius), radius: radius, startAngle: .degrees(270), endAngle: .degrees(360), clockwise: false)
            path.addLine(to: CGPoint(x: right, y: top + length))
        }
    }
}
