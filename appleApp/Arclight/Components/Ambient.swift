import SwiftUI

struct AmbientTop: View {
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    private static let staticHeight: CGFloat = 520
    private static let falloff = StaticFalloff(centerX: 0.3, centerY: 0.05, radiusX: 0.75, radiusY: 0.7)

    private var rings: RingPlacement { layout.isTablet ? .tablet : .phone }

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .topLeading) {
                StaticTexture(density: 0.42, alpha: 0.385, falloff: Self.falloff, fadesDown: true)
                    .frame(height: min(proxy.size.height, Self.staticHeight))
                RingLines(color: theme.colors.accentBright)
                    .frame(width: rings.size, height: rings.size)
                    .opacity(0.55)
                    .offset(x: proxy.size.width - rings.visibleWidth, y: rings.top)
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}

private struct RingPlacement {
    let size: CGFloat
    let visibleWidth: CGFloat
    let top: CGFloat

    static let tablet = RingPlacement(size: 560, visibleWidth: 300, top: -260)
    static let phone = RingPlacement(size: 300, visibleWidth: 170, top: -120)
}

private struct RingLines: View {
    let color: Color

    private static let tickCount = 96
    private static let majorTickEvery = 4
    private static let majorTick: CGFloat = 14
    private static let minorTick: CGFloat = 6
    private static let edge: CGFloat = 4
    private static let hairLine: CGFloat = 0.8

    var body: some View {
        Canvas { context, size in
            let half = size.width / 2
            let center = CGPoint(x: half, y: half)
            let outer = half - Self.edge
            stroke(&context, circle(center, outer), color.opacity(0.16))
            stroke(&context, ticks(center, outer), color.opacity(0.14))
            stroke(&context, circle(center, half * 0.84), color.opacity(0.09))
            context.stroke(circle(center, half * 0.68), with: .color(color.opacity(0.08)), style: StrokeStyle(lineWidth: Self.hairLine, dash: [2, 6]))
            stroke(&context, circle(center, half * 0.5), color.opacity(0.06))
        }
    }

    private func stroke(_ context: inout GraphicsContext, _ path: Path, _ color: Color) {
        context.stroke(path, with: .color(color), lineWidth: Self.hairLine)
    }

    private func circle(_ center: CGPoint, _ radius: CGFloat) -> Path {
        Path(ellipseIn: CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2))
    }

    private func ticks(_ center: CGPoint, _ outer: CGFloat) -> Path {
        Path { path in
            for index in 0..<Self.tickCount {
                let angle = Double(index) * 2 * .pi / Double(Self.tickCount)
                let length = index % Self.majorTickEvery == 0 ? Self.majorTick : Self.minorTick
                let direction = CGPoint(x: cos(angle), y: sin(angle))
                path.move(to: CGPoint(x: center.x + direction.x * outer, y: center.y + direction.y * outer))
                path.addLine(to: CGPoint(x: center.x + direction.x * (outer - length), y: center.y + direction.y * (outer - length)))
            }
        }
    }
}
