import SwiftUI

let settingsMaxWidth: CGFloat = 640

struct SettingsPage<Content: View>: View {
    let title: String
    var isInline = false
    var action: TitleAction?
    @ViewBuilder let content: () -> Content
    @Environment(\.dismiss) private var dismiss
    @Environment(\.isInSettingsPane) private var isInSettingsPane
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                if isInSettingsPane {
                    paneHeader
                } else if !isInline {
                    LargeTitle(text: title).padding(.horizontal, Space.xl - Space.l)
                }
                content()
            }
            .settingsColumn()
        }
        .backBar(title: isInline && !isInSettingsPane ? title : nil, action: isInSettingsPane ? nil : action, inset: isInline ? Space.l : Space.xl) { dismiss() }
        .denScreen()
    }

    private var paneHeader: some View {
        HStack(spacing: Space.l) {
            LargeTitle(text: title).padding(.horizontal, Space.xl - Space.l)
            Spacer(minLength: 0)
            if let action {
                Button(action: action.run) {
                    HStack(spacing: Space.xs) {
                        IconImage(.plus, size: 19)
                        Text(action.label)
                    }
                }
                .buttonStyle(ArclightButtonStyle(isCompact: true))
                .fixedSize()
            }
        }
    }
}

extension View {
    func settingsColumn() -> some View {
        modifier(SettingsColumn())
    }
}

private struct SettingsColumn: ViewModifier {
    @Environment(\.isInSettingsPane) private var isInSettingsPane

    func body(content: Content) -> some View {
        content
            .frame(maxWidth: isInSettingsPane ? paneContentMaxWidth : settingsMaxWidth, alignment: .leading)
            .padding(.horizontal, isInSettingsPane ? paneInset : Space.l)
            .padding(.top, isInSettingsPane ? paneInset : Space.xs)
            .padding(.bottom, Space.xxl)
            .frame(maxWidth: .infinity)
    }
}

private let paneInset: CGFloat = 30
private let paneContentMaxWidth: CGFloat = 720

struct SettingsGroup<Content: View>: View {
    var header: String?
    var footer: String?
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            if let header { SettingsGroupHeader(text: header) }
            ListCard(content: content)
            if let footer { SettingsGroupFooter(text: footer) }
        }
    }
}

struct SettingsGroupHeader: View {
    let text: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(text)
            .textStyle(.secondary)
            .fontWeight(.semibold)
            .foregroundStyle(theme.colors.muted)
            .padding(.leading, 6)
    }
}

struct SettingsGroupFooter: View {
    let text: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(text)
            .textStyle(.caption)
            .fontWeight(.regular)
            .foregroundStyle(theme.colors.muted)
            .padding(.horizontal, 6)
    }
}

struct ToggleRow: View {
    let title: String
    var subtitle: String?
    var icon: ArclightIcon?
    @Binding var isOn: Bool

    var body: some View {
        ListRow(title: title, subtitle: subtitle, showsChevron: false) {
            if let icon { IconTile(icon: icon) }
        } trailing: {
            Toggle(isOn: $isOn) { EmptyView() }
                .toggleStyle(ArclightToggleStyle())
                .fixedSize()
                .accessibilityLabel(title)
        }
    }
}

struct DangerRow: View {
    let title: String
    var isLoading = false
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            Text(title)
                .textStyle(.bodyStrong)
                .foregroundStyle(theme.colors.danger)
                .showsProgress(isLoading, tint: theme.colors.danger)
                .frame(maxWidth: .infinity, minHeight: 54)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }
}

struct NavigationRow<Leading: View>: View {
    let route: Route
    let title: String
    var subtitle: String?
    var value: String?
    @ViewBuilder var leading: () -> Leading

    var body: some View {
        SettingsLink(route: route) {
            ListRow(title: title, subtitle: subtitle, value: value, leading: leading, trailing: { EmptyView() })
        }
    }
}

struct SettingsLink<Label: View>: View {
    let route: Route
    @ViewBuilder let label: () -> Label
    @Environment(\.settingsSelection) private var selection

    var body: some View {
        if let selection {
            Button { selection.select(route) } label: { label().environment(\.isRowSelected, selection.page == route) }
                .buttonStyle(.plain)
        } else {
            NavigationLink(value: route, label: label).buttonStyle(.plain)
        }
    }
}

extension NavigationRow where Leading == EmptyView {
    init(route: Route, title: String, subtitle: String? = nil, value: String? = nil) {
        self.init(route: route, title: title, subtitle: subtitle, value: value, leading: { EmptyView() })
    }
}

extension NavigationRow where Leading == IconTile {
    init(route: Route, title: String, icon: ArclightIcon, value: String? = nil) {
        self.init(route: route, title: title, value: value, leading: { IconTile(icon: icon) })
    }
}
