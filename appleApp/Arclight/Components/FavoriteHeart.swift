import SwiftUI

struct FavoriteHeart: View {
    let isOn: Bool
    let flash: Double
    let size: CGFloat
    @Environment(\.theme) private var theme

    var body: some View {
        ZStack {
            if isOn {
                HeartShape().fill(theme.colors.glitchWarm.opacity(flash)).offset(x: -2 * flash)
                HeartShape().fill(theme.colors.glitchCool.opacity(flash)).offset(x: 2 * flash)
                HeartShape()
                    .fill(theme.colors.accent)
                    .shadow(color: theme.colors.accent, radius: 4 + 4 * flash)
                    .shadow(color: theme.colors.accentBright.opacity(0.5 + 0.5 * flash), radius: 2)
            } else {
                HeartShape().stroke(theme.colors.text, style: StrokeStyle(lineWidth: size * 0.09, lineJoin: .round))
            }
        }
        .frame(width: size, height: size)
        .scaleEffect(1 + flash * 0.15)
    }
}

private nonisolated struct HeartShape: Shape {
    func path(in rect: CGRect) -> Path {
        let unit = min(rect.width, rect.height) / 14
        let origin = CGPoint(x: rect.midX - 7 * unit, y: rect.midY - 7 * unit)
        func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: origin.x + x * unit, y: origin.y + y * unit) }
        let lobeSweep = Angle.degrees(139.1)
        var path = Path()
        path.move(to: point(7, 14))
        path.addCurve(to: point(0, 4), control1: point(7, 14), control2: point(0, 9.6))
        path.addRelativeArc(center: point(4, 4), radius: 4 * unit, startAngle: .degrees(180), delta: lobeSweep)
        path.addRelativeArc(center: point(10, 4), radius: 4 * unit, startAngle: .degrees(220.9), delta: lobeSweep)
        path.addCurve(to: point(7, 14), control1: point(14, 9.6), control2: point(7, 14))
        path.closeSubpath()
        return path
    }
}
