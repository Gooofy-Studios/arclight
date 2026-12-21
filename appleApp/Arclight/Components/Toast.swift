import SwiftUI

struct Toast: View {
    let text: String
    var actionLabel: String?
    var action: () -> Void = {}
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.s) {
            ArclightMark(height: 15)
            Text(text).textStyle(.bodyStrong).lineLimit(1)
            if let actionLabel {
                Button(actionLabel, action: action)
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
                    .buttonStyle(.plain)
                    .padding(.leading, Space.xxs)
            }
        }
        .foregroundStyle(theme.colors.text)
        .padding(.leading, Space.l)
        .padding(.trailing, Space.m)
        .padding(.vertical, Space.s)
        .background(theme.colors.surface.opacity(0.94), in: Capsule())
        .overlay(Capsule().stroke(theme.colors.accentBright.opacity(0.27)))
        .shadow(color: theme.colors.accent.opacity(0.2), radius: 24)
        .padding(.horizontal, Space.l)
        .transition(.move(edge: .bottom).combined(with: .opacity))
    }
}
