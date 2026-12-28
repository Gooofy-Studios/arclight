import SwiftUI

struct CircleMenu<Options: View>: View {
    let icon: ArclightIcon
    let label: String
    let isActive: Bool
    @ViewBuilder let options: () -> Options
    @Environment(\.theme) private var theme

    var body: some View {
        Menu(content: options) {
            CircleIcon(icon: icon, tint: isActive ? theme.colors.accent : nil)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}
