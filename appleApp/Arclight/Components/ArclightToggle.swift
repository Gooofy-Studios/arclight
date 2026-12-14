import SwiftUI

struct ArclightToggleStyle: ToggleStyle {
    @Environment(\.theme) private var theme

    func makeBody(configuration: Configuration) -> some View {
        HStack {
            configuration.label
            Spacer(minLength: Space.s)
            Capsule()
                .fill(configuration.isOn ? theme.colors.accent : theme.colors.raised)
                .frame(width: 52, height: 32)
                .overlay(alignment: configuration.isOn ? .trailing : .leading) {
                    Circle().fill(.white).frame(width: 26, height: 26).padding(3).shadow(radius: 1, y: 1)
                }
                .animation(.snappy(duration: 0.2), value: configuration.isOn)
                .onTapGesture { configuration.isOn.toggle() }
        }
    }
}
