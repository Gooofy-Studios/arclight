import SwiftUI

struct ArclightTextField: View {
    let label: String
    @Binding var text: String
    var placeholder = ""
    var isSecret = false
    @FocusState private var isFocused: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            FieldLabel(text: label)
            field
                .textStyle(.body)
                .focused($isFocused)
                .padding(.horizontal, 20)
                .frame(height: Control.field)
                .background(theme.colors.surface, in: Capsule())
                .overlay(Capsule().stroke(isFocused ? theme.colors.accent : theme.colors.line, lineWidth: isFocused ? 2 : 1))
        }
    }

    @ViewBuilder private var field: some View {
        let prompt = Text(placeholder).foregroundStyle(theme.colors.muted)
        if isSecret {
            SecureField(label, text: $text, prompt: prompt)
        } else {
            TextField(label, text: $text, prompt: prompt)
        }
    }
}

struct FieldLabel: View {
    let text: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(text)
            .textStyle(.bodyStrong)
            .foregroundStyle(theme.colors.muted)
            .padding(.leading, Space.xxs)
    }
}
