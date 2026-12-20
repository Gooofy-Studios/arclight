import SwiftUI

private nonisolated let viewBox = CGRect(x: 14, y: 12, width: 92, height: 96)
private nonisolated let boltOutline: [CGPoint] = [
    CGPoint(x: 74, y: 14), CGPoint(x: 34, y: 66), CGPoint(x: 56, y: 66),
    CGPoint(x: 44, y: 106), CGPoint(x: 88, y: 50), CGPoint(x: 64, y: 50),
]
private nonisolated let stripePitch: CGFloat = 9
private nonisolated let stripeHeight: CGFloat = 5.5

struct ArclightMark: View {
    var height: CGFloat = 26
    @Environment(\.theme) private var theme

    static func width(height: CGFloat) -> CGFloat { height * viewBox.width / viewBox.height }

    var body: some View {
        LinearGradient(colors: [theme.colors.accentBright, theme.colors.accent], startPoint: .top, endPoint: .bottom)
            .mask(Stripes())
            .clipShape(Bolt())
            .frame(width: Self.width(height: height), height: height)
            .accessibilityHidden(true)
    }
}

struct AppTile: View {
    var size: CGFloat = 92
    @Environment(\.theme) private var theme

    var body: some View {
        ArclightMark(height: size * 0.52)
            .frame(width: size, height: size)
            .background(LinearGradient(colors: [theme.colors.tileTop, theme.colors.tileBottom], startPoint: .top, endPoint: .bottom), in: .rect(cornerRadius: size * 0.24))
            .shadow(color: theme.colors.shadow, radius: 14, y: 10)
    }
}

private nonisolated struct Bolt: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.addLines(boltOutline.map { mark($0, in: rect) })
            path.closeSubpath()
        }
    }
}

private nonisolated struct Stripes: Shape {
    func path(in rect: CGRect) -> Path {
        let scale = rect.height / viewBox.height
        return Path { path in
            for top in stride(from: CGFloat(14), to: viewBox.maxY, by: stripePitch) {
                path.addRect(CGRect(x: 0, y: (top - viewBox.minY) * scale, width: rect.width, height: stripeHeight * scale))
            }
        }
    }
}

private nonisolated func mark(_ point: CGPoint, in rect: CGRect) -> CGPoint {
    let scale = rect.height / viewBox.height
    return CGPoint(x: rect.minX + (point.x - viewBox.minX) * scale, y: rect.minY + (point.y - viewBox.minY) * scale)
}

struct Wordmark: View {
    var height: CGFloat = 36
    @Environment(\.theme) private var theme

    var body: some View {
        Image(imageName)
            .resizable()
            .scaledToFit()
            .frame(height: height)
            .accessibilityLabel("Arclight")
    }

    private var imageName: String {
        switch theme.name {
        case .charcoal: "WordmarkCharcoal"
        case .storm: "WordmarkStorm"
        }
    }
}
