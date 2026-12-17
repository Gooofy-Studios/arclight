import SwiftUI

struct ImdbMark: View {
    var body: some View {
        Text("IMDb")
            .font(.system(size: 12, weight: .black))
            .foregroundStyle(.black)
            .padding(.horizontal, 5)
            .padding(.vertical, 2)
            .background(imdbYellow, in: .rect(cornerRadius: 4))
            .accessibilityHidden(true)
    }
}

struct TomatoMark: View {
    let isFresh: Bool

    var body: some View {
        Group {
            if isFresh {
                ZStack(alignment: .top) {
                    Circle().fill(tomatoRed).padding(.top, 3)
                    Ellipse().fill(leafGreen).frame(width: 10, height: 4)
                }
            } else {
                Splat().fill(splatGreen)
            }
        }
        .frame(width: markSize, height: markSize)
        .accessibilityHidden(true)
    }
}

private nonisolated struct Splat: Shape {
    func path(in rect: CGRect) -> Path {
        let center = CGPoint(x: rect.midX, y: rect.midY)
        let radius = min(rect.width, rect.height) / 2
        var path = Path()
        for (index, scale) in splatRadii.enumerated() {
            let angle = Double(index) / Double(splatRadii.count) * 2 * .pi - .pi / 2
            let point = CGPoint(x: center.x + cos(angle) * radius * scale, y: center.y + sin(angle) * radius * scale)
            if index == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        path.closeSubpath()
        return path
    }
}

nonisolated private let markSize: CGFloat = 18
nonisolated private let imdbYellow = Color(red: 0.96, green: 0.77, blue: 0.09)
nonisolated private let tomatoRed = Color(red: 0.98, green: 0.2, blue: 0.04)
nonisolated private let leafGreen = Color(red: 0.0, green: 0.55, blue: 0.2)
nonisolated private let splatGreen = Color(red: 0.04, green: 0.78, blue: 0.33)
nonisolated private let splatRadii: [CGFloat] = [1, 0.62, 0.9, 0.55, 1, 0.6, 0.85, 0.58, 0.95, 0.6]
