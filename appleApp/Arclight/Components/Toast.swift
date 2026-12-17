import SwiftUI

struct Toast: View {
    let icon: ArclightIcon?
    let text: String
    var actionLabel: String?
    var action: () -> Void = {}
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.s) {
            if let icon {
                IconImage(icon, size: 18).foregroundStyle(theme.colors.accent)
            }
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
        .background(theme.colors.surface, in: Capsule())
        .overlay(Capsule().stroke(theme.colors.line))
        .shadow(color: theme.colors.shadow, radius: 15, y: 14)
        .padding(.horizontal, Space.l)
        .transition(.move(edge: .bottom).combined(with: .opacity))
    }
}
