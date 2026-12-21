import Shared
import SwiftUI

struct HomeServerButton: View {
    let menu: HomeServerMenu
    let onChoose: (String?) -> Void
    @Environment(\.theme) private var theme

    private static var height: CGFloat { 38 }

    var body: some View {
        Menu {
            ForEach(menu.options, id: \.self) { option in
                CheckedMenuButton(title: option.name, isSelected: option.sourceId == menu.chosen) { onChoose(option.sourceId) }
            }
        } label: {
            HStack(spacing: Space.xs) {
                IconImage(.server, size: 16).foregroundStyle(theme.colors.accent)
                Text(menu.label).textStyle(.bodyStrong).lineLimit(1)
                IconImage(.down, size: 14).foregroundStyle(theme.colors.muted)
            }
            .foregroundStyle(theme.colors.text)
            .padding(.horizontal, 14)
            .frame(height: Self.height)
            .background(theme.colors.glass, in: Capsule())
            .overlay(Capsule().stroke(theme.colors.line))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Server: \(menu.label)")
    }
}
