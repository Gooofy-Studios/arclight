import SwiftUI

struct ArclightToggleStyle: ToggleStyle {
    @Environment(\.theme) private var theme

    func makeBody(configuration: Configuration) -> some View {
        HStack {
            configuration.label
            Spacer(minLength: Space.s)
            Capsule()
                .fill(configuration.isOn ? theme.colors.accent.opacity(theme.isDark ? 0.33 : 1) : theme.colors.raised)
                .frame(width: 52, height: 32)
                .overlay(alignment: configuration.isOn ? .trailing : .leading) {
                    Circle()
                        .fill(configuration.isOn ? theme.colors.ringMark : theme.colors.muted)
                        .frame(width: 26, height: 26)
                        .bulbGlow(theme.colors.accentBright, isLit: configuration.isOn)
                        .padding(3)
                }
                .animation(.snappy(duration: 0.2), value: configuration.isOn)
                .onTapGesture { configuration.isOn.toggle() }
        }
    }
}
