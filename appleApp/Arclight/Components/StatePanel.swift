import SwiftUI

struct StatePanel<Content: View>: View {
    private static var maxWidth: CGFloat { 340 }
    private static var minHeight: CGFloat { 150 }
    private static var edgeShift: CGFloat { 4 }
    private static var markHeight: CGFloat { 22 }

    var shakes = false
    @ViewBuilder let content: () -> Content
    @State private var shake = 0.0
    @Environment(\.theme) private var theme
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        VStack(spacing: Space.xxs) {
            ArclightMark(height: Self.markHeight).padding(.bottom, Space.xs)
            content()
        }
        .idleTear()
        .padding(Space.l)
        .frame(maxWidth: Self.maxWidth, minHeight: Self.minHeight)
        .background(theme.colors.surface)
        .clipShape(.rect(cornerRadius: Radius.xl))
        .background { edges }
        .offset(x: shake * Self.edgeShift * 2)
        .task { await shakeOnce() }
    }

    @ViewBuilder private var edges: some View {
        if shake != 0 {
            ZStack {
                RoundedRectangle(cornerRadius: Radius.xl).fill(theme.colors.glitchWarm.opacity(0.55)).offset(x: -Self.edgeShift)
                RoundedRectangle(cornerRadius: Radius.xl).fill(theme.colors.glitchCool.opacity(0.55)).offset(x: Self.edgeShift)
            }
        }
    }

    private func shakeOnce() async {
        guard shakes, !reducesMotion else { return }
        for step in [1, -0.75, 0.5, -0.25, 0] {
            withAnimation(.linear(duration: 0.08)) { shake = step }
            try? await Task.sleep(for: .milliseconds(80))
        }
    }
}

struct ErrorCard: View {
    let message: String
    var onRetry: (() -> Void)?
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.l) {
            StatePanel(shakes: true) {
                Text(message).textStyle(.bodyStrong).foregroundStyle(theme.colors.text).multilineTextAlignment(.center)
            }
            if let onRetry {
                Button("Try again", action: onRetry).buttonStyle(ArclightButtonStyle(kind: .secondary, isCompact: true))
            }
        }
        .frame(maxWidth: .infinity)
    }
}

struct OffTheAirCard: View {
    let title: String
    let notice: String
    let retryLabel: String
    let tuningLabel: String
    let isTuning: Bool
    let onRetry: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        StatePanel {
            Text(title).textStyle(.title).foregroundStyle(theme.colors.text)
            Text(notice).textStyle(.caption).foregroundStyle(theme.colors.muted).multilineTextAlignment(.center)
            ZStack {
                if isTuning {
                    tuning
                } else {
                    Button(retryLabel, action: onRetry)
                        .buttonStyle(ArclightButtonStyle(kind: .secondary, isCompact: true))
                }
            }
            .frame(height: Control.iconButton)
            .padding(.top, Space.xs)
        }
        .frame(maxWidth: .infinity)
    }

    private var tuning: some View {
        VStack(spacing: Space.xxs) {
            SweepingDial(count: 18).frame(width: 140)
            Text(tuningLabel.uppercased())
                .textStyle(.caption)
                .fontWeight(.bold)
                .tracking(2)
                .foregroundStyle(theme.colors.accent)
        }
    }
}
