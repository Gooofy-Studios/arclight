import SwiftUI

struct Avatar: View {
    let name: String
    var size: CGFloat = 38
    @Environment(\.theme) private var theme

    var body: some View {
        Text(name.prefix(1).uppercased())
            .font(.custom(TextToken.section.fontFamily, size: size * 0.42))
            .foregroundStyle(theme.colors.onAccent)
            .frame(width: size, height: size)
            .background(theme.colors.accent, in: Circle())
    }
}
