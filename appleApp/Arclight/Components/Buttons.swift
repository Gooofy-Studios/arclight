import Shared
import SwiftUI

enum ButtonKind { case primary, secondary, ghost }

struct ArclightButtonStyle: ButtonStyle {
    private static var compactHeight: CGFloat { 46 }

    var kind: ButtonKind = .primary
    var isCompact = false
    @Environment(\.theme) private var theme
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .textStyle(.button)
            .foregroundStyle(content)
            .frame(maxWidth: .infinity, minHeight: isCompact ? Self.compactHeight : Control.button)
            .padding(.horizontal, isCompact ? Space.s : Space.xl)
            .background(container, in: Capsule())
            .shadow(color: kind == .primary ? theme.colors.shadow : .clear, radius: 12, y: 8)
            .opacity(isEnabled ? (configuration.isPressed ? 0.8 : 1) : 0.45)
    }

    private var container: Color {
        switch kind {
        case .primary: theme.colors.accent
        case .secondary: theme.colors.raised
        case .ghost: .clear
        }
    }

    private var content: Color {
        switch kind {
        case .primary: theme.colors.onAccent
        case .secondary: theme.colors.text
        case .ghost: theme.colors.accent
        }
    }
}

struct CircleButton: View {
    let icon: ArclightIcon
    let label: String
    var size: CGFloat = Control.iconButton
    var container: Color?
    var tint: Color?
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            IconImage(icon, size: size * 0.45)
                .foregroundStyle(tint ?? theme.colors.text)
                .frame(width: size, height: size)
                .background(container ?? theme.colors.glass, in: Circle())
                .overlay(Circle().stroke(theme.colors.line))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

struct PlayButtonLabel: View {
    let label: PlayLabel

    var body: some View {
        HStack(spacing: 10) {
            IconImage(.play, size: 18)
            Text(label.title)
            if let detail = label.detail {
                Text(detail).fontWeight(.regular).opacity(0.72).lineLimit(1)
            }
        }
    }
}
