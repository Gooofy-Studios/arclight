import SwiftUI

struct ListCard<Content: View>: View {
    @ViewBuilder let content: () -> Content
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0, content: content)
            .background(theme.colors.surface, in: .rect(cornerRadius: Radius.l))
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

    var body: some View {
        HStack(spacing: Space.s) {
            leading()
            VStack(alignment: .leading, spacing: 1) {
                Text(title).textStyle(.bodyStrong).lineLimit(2)
                if let subtitle {
                    Text(subtitle).textStyle(.secondary).foregroundStyle(theme.colors.muted).lineLimit(3)
                }
            }
            Spacer(minLength: Space.xs)
            if let value {
                Text(value).textStyle(.body).foregroundStyle(theme.colors.muted).multilineTextAlignment(.trailing)
            }
            trailing()
            if showsChevron {
                IconImage(.chev, size: 18).foregroundStyle(theme.colors.muted)
            }
        }
        .padding(.horizontal, Space.l)
        .padding(.vertical, 14)
        .contentShape(.rect)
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

    var body: some View {
        IconImage(icon, size: 18)
            .foregroundStyle(theme.colors.accent)
            .frame(width: 32, height: 32)
            .background(theme.colors.accent.opacity(0.16), in: .rect(cornerRadius: 10))
    }
}
