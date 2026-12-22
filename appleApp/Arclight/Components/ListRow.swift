import SwiftUI

struct ListCard<Content: View>: View {
    @ViewBuilder let content: () -> Content
    @Environment(\.theme) private var theme
    @Environment(\.isInSettingsPane) private var isInSettingsPane

    private var container: Color {
        guard isInSettingsPane else { return theme.colors.surface }
        return theme.isDark ? theme.colors.bg : theme.colors.bgRaised
    }

    var body: some View {
        VStack(spacing: 0, content: content)
            .background(container)
            .clipShape(.rect(cornerRadius: Radius.l))
            .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(theme.colors.line))
    }
}

struct ListDivider: View {
    @Environment(\.theme) private var theme

    var body: some View {
        Rectangle().fill(theme.colors.line).frame(height: 1)
    }
}

struct ListRow<Leading: View, Trailing: View>: View {
    let title: String
    var subtitle: String?
    var value: String?
    var showsChevron = true
    @ViewBuilder var leading: () -> Leading
    @ViewBuilder var trailing: () -> Trailing
    @Environment(\.theme) private var theme
    @Environment(\.isRowSelected) private var isSelected

    private var secondary: Color { isSelected ? theme.colors.onAccent.opacity(0.75) : theme.colors.muted }

    var body: some View {
        HStack(spacing: Space.s) {
            leading()
            VStack(alignment: .leading, spacing: 1) {
                Text(title).textStyle(.bodyStrong).lineLimit(2)
                if let subtitle {
                    Text(subtitle).textStyle(.secondary).foregroundStyle(secondary).lineLimit(3)
                }
            }
            Spacer(minLength: Space.xs)
            if let value {
                Text(value).textStyle(.body).foregroundStyle(secondary).multilineTextAlignment(.trailing)
            }
            trailing()
            if showsChevron {
                IconImage(.chev, size: 18).foregroundStyle(secondary)
            }
        }
        .foregroundStyle(isSelected ? theme.colors.onAccent : theme.colors.text)
        .padding(.horizontal, Space.l)
        .padding(.vertical, 14)
        .background(isSelected ? theme.colors.accent : .clear)
        .contentShape(.rect)
        .pointerHighlight(Rectangle(), isEnabled: showsChevron)
    }
}

extension ListRow where Leading == IconTile, Trailing == EmptyView {
    init(_ title: String, icon: ArclightIcon, subtitle: String? = nil, value: String? = nil) {
        self.init(title: title, subtitle: subtitle, value: value, leading: { IconTile(icon: icon) }, trailing: { EmptyView() })
    }
}

struct IconTile: View {
    let icon: ArclightIcon
    @Environment(\.theme) private var theme
    @Environment(\.isRowSelected) private var isSelected

    var body: some View {
        IconImage(icon, size: 18)
            .foregroundStyle(isSelected ? theme.colors.onAccent : theme.colors.accent)
            .frame(width: 32, height: 32)
            .background(isSelected ? .black.opacity(0.14) : theme.colors.accent.opacity(0.16), in: .rect(cornerRadius: 10))
    }
}
