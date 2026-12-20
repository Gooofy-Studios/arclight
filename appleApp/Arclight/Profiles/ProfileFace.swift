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
            .overlay(Circle().stroke(theme.colors.accentBright.opacity(0.33)))
    }
}

extension View {
    func avatarRing() -> some View {
        modifier(AvatarRing())
    }
}
