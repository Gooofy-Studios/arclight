import Shared
import SwiftUI

struct PlayerLoadingView: View {
    private static var tick: Duration { .seconds(1) }
    private static var dialTicks: Int { 28 }
    private static var dialMaxWidth: CGFloat { 380 }
    private static var dialWidthShare: CGFloat { 0.7 }

    let isConverted: Bool
    let hasStarted: Bool
    @State private var elapsed = 0.0
    @Environment(\.theme) private var theme

    var body: some View {
        GeometryReader { proxy in
            VStack(spacing: Space.m) {
                SweepingDial(count: Self.dialTicks)
                    .frame(width: min(Self.dialMaxWidth, proxy.size.width * Self.dialWidthShare))
                Text("Tuning in…".uppercased())
                    .textStyle(.bodyStrong)
                    .tracking(3)
                    .foregroundStyle(theme.colors.accentBright)
                    .shadow(color: .black.opacity(0.6), radius: 4)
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
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(.black.opacity(0.45))
        .ignoresSafeArea()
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
