import SwiftUI

struct ArclightTextField: View {
    let label: String
    @Binding var text: String
    var placeholder = ""
    var isSecret = false
    var prefix: FieldPrefix?
    @FocusState private var isFocused: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            FieldLabel(text: label)
            HStack(spacing: Space.s) {
                if let prefix { PrefixButton(prefix: prefix) }
                field
                    .textStyle(.body)
                    .focused($isFocused)
            }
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

struct FieldPrefix {
    let label: String
    let action: () -> Void
}

private struct PrefixButton: View {
    let prefix: FieldPrefix
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: prefix.action) {
            HStack(spacing: Space.xxs) {
                Text(prefix.label).textStyle(.bodyStrong)
                IconImage(.down, size: 14)
            }
            .foregroundStyle(theme.colors.accent)
        }
        .buttonStyle(.plain)
        Rectangle().fill(theme.colors.line).frame(width: 1, height: 22)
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
