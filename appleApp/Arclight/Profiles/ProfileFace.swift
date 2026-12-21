import SwiftUI

struct ProfileFace: View {
    let initial: String
    let avatar: Int32
    var size: CGFloat = 52
    var cornerRadius: CGFloat?

    private var colors: [Color] { Avatars.gradients[Int(avatar) % Avatars.gradients.count] }

    var body: some View {
        Text(initial)
            .font(.custom(TextToken.largeTitle.fontFamily, size: size * 0.42))
            .foregroundStyle(.white)
            .frame(width: size, height: size)
            .background(
                LinearGradient(colors: colors, startPoint: .topLeading, endPoint: .bottomTrailing),
                in: RoundedRectangle(cornerRadius: cornerRadius ?? size / 2)
            )
    }
}

private struct AvatarRing: ViewModifier {
    @Environment(\.theme) private var theme

    func body(content: Content) -> some View {
        content
            .padding(5)
            .background(theme.colors.bg.opacity(0.53), in: Circle())
            .overlay(TickRing().stroke(theme.colors.accentBright.opacity(0.5), lineWidth: 1))
    }
}

private nonisolated struct TickRing: Shape {
    private static let count = 60
    private static let majorEvery = 5
    private static let tick: CGFloat = 3
    private static let majorTick: CGFloat = 4.5

    func path(in rect: CGRect) -> Path {
        let center = CGPoint(x: rect.midX, y: rect.midY)
        let outer = min(rect.width, rect.height) / 2 - 0.5
        return Path { path in
            for index in 0..<Self.count {
                let angle = Double(index) / Double(Self.count) * 2 * .pi
                let length = index.isMultiple(of: Self.majorEvery) ? Self.majorTick : Self.tick
                let direction = CGPoint(x: cos(angle), y: sin(angle))
                path.move(to: CGPoint(x: center.x + direction.x * (outer - length), y: center.y + direction.y * (outer - length)))
                path.addLine(to: CGPoint(x: center.x + direction.x * outer, y: center.y + direction.y * outer))
            }
        }
    }
}

extension View {
    func avatarRing() -> some View {
        modifier(AvatarRing())
    }
}
