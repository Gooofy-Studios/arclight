import SwiftUI

extension View {
    func toast(_ text: String, trigger: Int) -> some View {
        modifier(BriefToast(text: text, trigger: trigger))
    }
}

private struct BriefToast: ViewModifier {
    let text: String
    let trigger: Int
    @State private var isShown = false

    func body(content: Content) -> some View {
        content
            .overlay(alignment: .bottom) {
                if isShown { Toast(text: text).padding(.bottom, Space.xs) }
            }
            .animation(.snappy, value: isShown)
            .task(id: trigger) { await show() }
    }

    private func show() async {
        guard trigger > 0 else { return }
        isShown = true
        AccessibilityNotification.Announcement(text).post()
        guard (try? await Task.sleep(for: .seconds(2))) != nil else { return }
        isShown = false
    }
}

struct Toast: View {
    let text: String
    var actionLabel: String?
    var action: () -> Void = {}
    var onDismiss: (() -> Void)?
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
        .gesture(DragGesture().onEnded { if $0.translation.height > 0 { onDismiss?() } }, isEnabled: onDismiss != nil)
        .transition(.move(edge: .bottom).combined(with: .opacity))
    }
}
