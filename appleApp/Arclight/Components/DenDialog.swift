import SwiftUI

private let dialogAnimation = Animation.smooth(duration: 0.25)

struct DenDialog: View {
    let icon: ArclightIcon
    let title: String
    let message: String
    let confirm: String
    var link: DialogLink?
    let onConfirm: () -> Void
    let onCancel: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            IconImage(icon, size: 28)
                .foregroundStyle(theme.colors.danger)
                .frame(width: 56, height: 56)
                .background(theme.colors.danger.opacity(0.16), in: .rect(cornerRadius: Radius.m))
                .padding(.bottom, Space.m)
            Text(title).textStyle(.section)
            Text(message)
                .textStyle(.body)
                .foregroundStyle(theme.colors.muted)
                .padding(.top, 10)
                .padding(.bottom, Space.l)
            VStack(spacing: 10) {
                Button(confirm, action: onConfirm).buttonStyle(DialogButtonStyle(isDestructive: true))
                if let link {
                    Button(link.label, action: link.action).buttonStyle(DialogButtonStyle(isDestructive: false))
                }
                Button("Cancel", action: onCancel).buttonStyle(DialogButtonStyle(isDestructive: false))
            }
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, Space.xl)
        .padding(.top, 26)
        .padding(.bottom, Space.l)
        .frame(maxWidth: 420)
        .background(theme.colors.surface, in: .rect(cornerRadius: 32))
        .shadow(color: theme.colors.shadow, radius: 30, y: 24)
        .padding(.horizontal, 34)
    }
}

struct DialogLink {
    let label: String
    let action: () -> Void
}

private struct DialogButtonStyle: ButtonStyle {
    let isDestructive: Bool
    @Environment(\.theme) private var theme

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .textStyle(.button)
            .foregroundStyle(isDestructive ? Color.white : theme.colors.text)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(isDestructive ? theme.colors.danger : theme.colors.raised, in: Capsule())
            .opacity(configuration.isPressed ? 0.8 : 1)
    }
}

extension View {
    func denDialog<Dialog: View>(isPresented: Binding<Bool>, @ViewBuilder content: @escaping () -> Dialog) -> some View {
        modifier(DenDialogPresenter(isPresented: isPresented, dialog: content))
    }
}

private struct DenDialogPresenter<Dialog: View>: ViewModifier {
    @Binding var isPresented: Bool
    @ViewBuilder let dialog: () -> Dialog
    @State private var isCovering = false

    func body(content: Content) -> some View {
        content
            .fullScreenCover(isPresented: $isCovering) {
                DialogContainer(isShown: isPresented, onDismiss: { isPresented = false }, dialog: dialog)
                    .presentationBackground(.clear)
            }
            .onChange(of: isPresented, initial: true) { _, shown in
                if shown { cover(true) } else { lower() }
            }
    }

    private func lower() {
        Task {
            try? await Task.sleep(for: .milliseconds(250))
            if !isPresented { cover(false) }
        }
    }

    private func cover(_ covers: Bool) {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) { isCovering = covers }
    }
}

private struct DialogContainer<Dialog: View>: View {
    let isShown: Bool
    let onDismiss: () -> Void
    @ViewBuilder let dialog: () -> Dialog
    @State private var hasAppeared = false

    private var isVisible: Bool { isShown && hasAppeared }

    var body: some View {
        ZStack {
            Color.black.opacity(isVisible ? 0.55 : 0)
                .ignoresSafeArea()
                .onTapGesture(perform: onDismiss)
            if isVisible {
                dialog().transition(.scale(scale: 0.94).combined(with: .opacity))
            }
        }
        .animation(dialogAnimation, value: isVisible)
        .onAppear { hasAppeared = true }
    }
}
