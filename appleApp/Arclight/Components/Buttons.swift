import Shared
import SwiftUI

enum ButtonKind { case primary, secondary, ghost }

struct ArclightButtonStyle: ButtonStyle {
    private static var compactHeight: CGFloat { 46 }

    var kind: ButtonKind = .primary
    var isCompact = false
    var isLoading = false
    @Environment(\.theme) private var theme
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .textStyle(.button)
            .foregroundStyle(content)
            .showsProgress(isLoading, tint: content)
            .frame(maxWidth: .infinity, minHeight: isCompact ? Self.compactHeight : Control.button)
            .padding(.horizontal, isCompact ? Space.s : Space.xl)
            .background(container, in: Capsule())
            .pointerHighlight()
            .pressGlitch(configuration.isPressed && kind == .primary)
            .shadow(color: kind == .primary ? theme.colors.shadow : .clear, radius: 12, y: 8)
            .opacity(isEnabled || isLoading ? (configuration.isPressed ? 0.8 : 1) : 0.45)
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

extension View {
    func showsProgress(_ isLoading: Bool, tint: Color) -> some View {
        opacity(isLoading ? 0 : 1).overlay { if isLoading { SweepingDial(count: 10, tint: tint).frame(width: 64) } }
    }
}

struct CircleButton: View {
    let icon: ArclightIcon
    let label: String
    var size: CGFloat = Control.iconButton
    var container: Color?
    var tint: Color?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            CircleIcon(icon: icon, size: size, container: container, tint: tint)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

struct BackButtons: View {
    let onBack: () -> Void
    @Environment(\.goHome) private var goHome

    var body: some View {
        HStack(spacing: Space.xs) {
            CircleButton(icon: .back, label: "Back", action: onBack)
            if let goHome {
                CircleButton(icon: .home, label: "Home") { goHome() }
            }
        }
    }

    static func width(showsHome: Bool) -> CGFloat {
        showsHome ? Control.iconButton * 2 + Space.xs : Control.iconButton
    }
}

struct CircleIcon: View {
    let icon: ArclightIcon
    var size: CGFloat = Control.iconButton
    var container: Color?
    var tint: Color?
    @Environment(\.theme) private var theme

    var body: some View {
        IconImage(icon, size: size * 0.45)
            .foregroundStyle(tint ?? theme.colors.text)
            .frame(width: size, height: size)
            .background(container ?? theme.colors.glass, in: Circle())
            .overlay(Circle().stroke(theme.colors.line))
            .pointerHighlight(Circle())
    }
}
