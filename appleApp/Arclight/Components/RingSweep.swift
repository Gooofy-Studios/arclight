import SwiftUI

extension EnvironmentValues {
    @Entry var ringSweep: Double = 0
}

extension Route {
    var startsPlayback: Bool {
        if case .player = self { true } else { false }
    }
}

enum RingSweep {
    private static var duration: Double { 0.5 }

    static func run(_ sweep: Binding<Double>, reducesMotion: Bool, then action: @escaping () -> Void) {
        guard !reducesMotion else { return action() }
        guard sweep.wrappedValue == 0 else { return }
        withAnimation(.easeInOut(duration: duration)) { sweep.wrappedValue = 1 } completion: {
            action()
            sweep.wrappedValue = 0
        }
    }
}

struct SweepPlayButton<Label: View>: View {
    var glitchesOnPress = false
    let action: () -> Void
    @ViewBuilder let label: () -> Label
    @State private var sweep = 0.0
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        Button {
            RingSweep.run($sweep, reducesMotion: reducesMotion, then: action)
        } label: {
            label().environment(\.ringSweep, sweep)
        }
        .buttonStyle(PressGlitchStyle(isEnabled: glitchesOnPress))
    }
}
