import Shared
import SwiftUI

private let headerButtonHeight: CGFloat = 38

struct HomeOutageButton: View {
    let notice: String
    let onRetry: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        CircleButton(icon: .alert, label: "\(notice). \(HomeCopy.shared.TRY_AGAIN)", size: headerButtonHeight, tint: theme.colors.danger, action: onRetry)
    }
}

struct HomeServerButton: View {
    let menu: HomeServerMenu
    var outage: String?
    var onRetry: () -> Void = {}
    let onChoose: (String?) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Menu {
            ForEach(menu.options, id: \.self) { option in
                CheckedMenuButton(title: option.name, isSelected: option.sourceId == menu.chosen) { onChoose(option.sourceId) }
            }
            if let outage {
                Section(outage) { Button(HomeCopy.shared.TRY_AGAIN, action: onRetry) }
            }
        } label: {
            HStack(spacing: Space.xs) {
                IconImage(outage == nil ? .server : .alert, size: 16).foregroundStyle(outage == nil ? theme.colors.accent : theme.colors.danger)
                Text(menu.label).textStyle(.bodyStrong).lineLimit(1)
                IconImage(.down, size: 14).foregroundStyle(theme.colors.muted)
            }
            .foregroundStyle(theme.colors.text)
            .padding(.horizontal, 14)
            .frame(height: headerButtonHeight)
            .background(theme.colors.glass, in: Capsule())
            .overlay(Capsule().stroke(theme.colors.line))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Server: \(menu.label)")
        .accessibilityHint(outage ?? "")
    }
}
