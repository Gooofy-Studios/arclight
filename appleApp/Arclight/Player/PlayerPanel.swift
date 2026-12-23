import Shared
import SwiftUI

enum PlayerPanelLayout {
    static var cornerRadius: CGFloat { 30 }
    static var sideWidth: CGFloat { 340 }
    static var sheetHeight: CGFloat { 470 }
    static var inset: CGFloat { 14 }
    static var rowInset: CGFloat { 22 }
}

struct PlayerPanel<Content: View, Footer: View>: View {
    let title: String
    let isSheet: Bool
    let onClose: () -> Void
    @ViewBuilder let content: () -> Content
    @ViewBuilder let footer: () -> Footer
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            header
            ViewThatFits(in: .vertical) {
                rows
                ScrollView { rows }
            }
            if !isSheet { Spacer(minLength: 0) }
            footer()
        }
        .foregroundStyle(theme.colors.text)
        .frame(width: isSheet ? nil : PlayerPanelLayout.sideWidth)
        .frame(maxHeight: isSheet ? PlayerPanelLayout.sheetHeight : .infinity, alignment: .top)
        .panelSurface()
        .padding(PlayerPanelLayout.inset)
    }

    private var rows: some View {
        VStack(alignment: .leading, spacing: 0) { content() }
            .padding(.bottom, Space.s)
    }

    private var header: some View {
        HStack {
            Text(title).textStyle(.section)
            Spacer()
            Button(action: onClose) {
                IconImage(.x, size: 20).opacity(0.7).frame(width: 36, height: 36).contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Close")
        }
        .padding(.leading, PlayerPanelLayout.rowInset)
        .padding(.trailing, Space.s)
        .padding(.top, Space.m)
        .padding(.bottom, Space.xxs)
    }
}

extension PlayerPanel where Footer == EmptyView {
    init(title: String, isSheet: Bool, onClose: @escaping () -> Void, @ViewBuilder content: @escaping () -> Content) {
        self.init(title: title, isSheet: isSheet, onClose: onClose, content: content, footer: { EmptyView() })
    }
}

extension View {
    func panelSurface() -> some View {
        modifier(PanelSurface())
    }
}

private struct PanelSurface: ViewModifier {
    @Environment(\.theme) private var theme

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: PlayerPanelLayout.cornerRadius)
        content
            .background(theme.colors.surface.opacity(0.9), in: shape)
            .background(.ultraThinMaterial, in: shape)
            .clipShape(shape)
            .overlay(shape.stroke(theme.colors.line))
    }
}

struct PanelOptionRow: View {
    let title: String
    var subtitle: String?
    var tag: String?
    let isSelected: Bool
    var isEnabled = true
    var inset = PlayerPanelLayout.rowInset
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                IconImage(.check, size: 20)
                    .foregroundStyle(theme.colors.accent)
                    .opacity(isSelected ? 1 : 0)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .textStyle(.bodyStrong)
                        .foregroundStyle(isSelected ? theme.colors.accent : theme.colors.text)
                    if let subtitle {
                        Text(subtitle).textStyle(.caption).foregroundStyle(theme.colors.muted)
                    }
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: Space.xs)
                if let tag { PanelTag(text: tag) }
            }
            .padding(.horizontal, inset)
            .padding(.vertical, 11)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .disabled(!isEnabled)
        .opacity(isEnabled ? 1 : 0.45)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

struct PanelTag: View {
    let text: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(text)
            .textStyle(.caption)
            .fontWeight(.heavy)
            .foregroundStyle(theme.colors.accent)
            .padding(.horizontal, 9)
            .padding(.vertical, 3)
            .background(theme.colors.accent.opacity(0.22), in: Capsule())
    }
}

struct PanelSectionHeader: View {
    let title: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(title.uppercased())
            .textStyle(.caption)
            .fontWeight(.bold)
            .tracking(0.7)
            .foregroundStyle(theme.colors.muted)
            .padding(.horizontal, PlayerPanelLayout.rowInset)
            .padding(.top, Space.s)
            .padding(.bottom, Space.xxs)
    }
}

struct PanelNavigationRow: View {
    let title: String
    let value: String?
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: Space.xs) {
                Text(title).textStyle(.bodyStrong)
                Spacer(minLength: Space.xs)
                if let value { Text(value).textStyle(.secondary).foregroundStyle(theme.colors.muted).lineLimit(1) }
                IconImage(.chev, size: 15).foregroundStyle(theme.colors.muted)
            }
            .padding(.horizontal, PlayerPanelLayout.rowInset)
            .padding(.vertical, 11)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }
}

struct PanelToggleRow: View {
    let title: String
    @Binding var isOn: Bool
    var subtitle: String?
    @Environment(\.theme) private var theme

    var body: some View {
        Toggle(isOn: $isOn) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).textStyle(.bodyStrong)
                if let subtitle {
                    Text(subtitle).textStyle(.caption).foregroundStyle(theme.colors.muted)
                }
            }
        }
        .toggleStyle(ArclightToggleStyle())
        .padding(.horizontal, PlayerPanelLayout.rowInset)
        .padding(.vertical, 6)
    }
}

struct PanelControlRow<Control: View>: View {
    let title: String
    @ViewBuilder let control: () -> Control

    var body: some View {
        HStack(spacing: Space.s) {
            Text(title).textStyle(.bodyStrong)
            Spacer(minLength: Space.xs)
            control()
        }
        .padding(.horizontal, PlayerPanelLayout.rowInset)
        .padding(.vertical, Space.xs)
    }
}

struct PanelFooterDivider: View {
    @Environment(\.theme) private var theme

    var body: some View {
        Rectangle().fill(theme.colors.line).frame(height: 1)
    }
}

struct PanelChoiceRow<Value: Hashable>: View {
    let title: String
    var subtitle: String?
    let options: [(value: Value, label: String)]
    @Binding var selection: Value
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).textStyle(.bodyStrong)
                if let subtitle { Text(subtitle).textStyle(.caption).foregroundStyle(theme.colors.muted) }
            }
            SegmentedControl(options: options, selection: $selection, style: options.count > roomyOptions ? .compact : .standard)
        }
        .padding(.horizontal, PlayerPanelLayout.rowInset)
        .padding(.vertical, Space.xs)
    }
}

struct PanelSyncFooter: View {
    let sync: SyncControl
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            PanelFooterDivider()
            HStack(spacing: Space.s) {
                Text(sync.title).textStyle(.body)
                Spacer()
                stepButton("−", label: "Earlier") { sync.onAdjust(-1) }
                Button(action: sync.onReset) {
                    Text(SyncOffsets.companion.label(seconds: sync.seconds)).textStyle(.bodyStrong).monospacedDigit()
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Reset sync")
                stepButton("+", label: "Later") { sync.onAdjust(1) }
            }
            .padding(.horizontal, PlayerPanelLayout.rowInset)
            .padding(.vertical, Space.s)
        }
    }

    private func stepButton(_ symbol: String, label: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(symbol)
                .textStyle(.bodyStrong)
                .frame(width: 32, height: 32)
                .background(theme.colors.raised, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

private let roomyOptions = 5
