import SwiftUI

struct SearchField: View {
    @Binding var text: String
    let placeholder: String
    let onSubmit: () -> Void
    let onCancel: () -> Void
    @FocusState private var isFocused: Bool
    @Environment(\.searchRequests) private var searchRequests
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.s) {
            IconImage(.search, size: 20).foregroundStyle(theme.colors.muted)
            TextField("Search", text: $text, prompt: Text(placeholder).foregroundStyle(theme.colors.muted))
                .textStyle(.body)
                .tint(theme.colors.accentBright)
                .focused($isFocused)
                .submitLabel(.search)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .onSubmit(onSubmit)
            if !text.isEmpty {
                Button("Cancel") {
                    isFocused = false
                    onCancel()
                }
                .textStyle(.bodyStrong)
                .foregroundStyle(theme.colors.accent)
                .buttonStyle(.plain)
            }
        }
        .padding(.leading, 20)
        .padding(.trailing, Space.l)
        .frame(height: Control.field)
        .background(theme.colors.surface, in: Capsule())
        .overlay(Capsule().stroke(theme.colors.accentBright.opacity(0.27)))
        .shadow(color: theme.colors.accent.opacity(0.13), radius: 18)
        .onChange(of: searchRequests) { isFocused = true }
    }
}

struct FilterChips<Value: Hashable>: View {
    let options: [(value: Value, label: String)]
    @Binding var selection: Value
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.xs) {
            ForEach(options, id: \.value) { option in
                let isSelected = option.value == selection
                Button { selection = option.value } label: {
                    FilterChipLabel(text: option.label, isSelected: isSelected)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
    }
}

struct FilterChipLabel: View {
    let text: String
    let isSelected: Bool
    var icon: ArclightIcon?
    var showsChevron = false
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 6) {
            if let icon {
                IconImage(icon, size: 16)
            }
            Text(text).textStyle(.bodyStrong).lineLimit(1)
            if showsChevron {
                IconImage(.down, size: 14)
            }
        }
        .foregroundStyle(isSelected ? theme.colors.onAccent : theme.colors.muted)
        .padding(.horizontal, Space.l)
        .padding(.vertical, 10)
        .background(isSelected ? theme.colors.accent : theme.colors.surface, in: Capsule())
        .overlay(Capsule().stroke(isSelected ? theme.colors.accent : theme.colors.line))
        .pointerHighlight()
    }
}
