import Shared
import SwiftUI

struct PlayerLoadingView: View {
    private static var tick: Duration { .seconds(1) }

    let isConverted: Bool
    let hasStarted: Bool
    @State private var elapsed = 0.0
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.s) {
            ProgressView().controlSize(.large).tint(theme.colors.accent)
            if let message {
                Text(message)
                    .textStyle(.secondary)
                    .foregroundStyle(.white)
                    .multilineTextAlignment(.center)
                    .shadow(color: .black.opacity(0.6), radius: 4)
                    .transition(.opacity)
            }
        }
        .padding(.horizontal, Space.xl)
        .animation(.default, value: message)
        .task { await countSeconds() }
    }

    private var message: String? {
        LoadingMessage.shared.text(elapsedSeconds: elapsed, isConverted: isConverted, hasStarted: hasStarted)
    }

    private func countSeconds() async {
        while !Task.isCancelled {
            try? await Task.sleep(for: Self.tick)
            elapsed += 1
        }
    }
}
