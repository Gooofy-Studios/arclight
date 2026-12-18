import SwiftUI

struct Pills: View {
    let labels: [String]
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 6) {
            ForEach(Array(labels.enumerated()), id: \.offset) { index, label in
                Text(label)
                    .textStyle(.caption)
                    .foregroundStyle(index == 0 ? theme.colors.onAccent : theme.colors.accent)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(index == 0 ? theme.colors.accent : .clear, in: Capsule())
                    .overlay(Capsule().stroke(theme.colors.accent, lineWidth: 1.5))
            }
        }
    }
}
