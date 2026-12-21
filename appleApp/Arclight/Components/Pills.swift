import SwiftUI

struct Pills: View {
    let labels: [String]
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 6) {
            ForEach(Array(labels.enumerated()), id: \.offset) { _, label in
                Text(label.uppercased())
                    .textStyle(.caption)
                    .fontWeight(.bold)
                    .tracking(0.7)
                    .foregroundStyle(theme.colors.accent)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(theme.colors.accent.opacity(0.1), in: .rect(cornerRadius: 6))
                    .overlay(RoundedRectangle(cornerRadius: 6).stroke(theme.colors.accent.opacity(0.6)))
                    .shadow(color: theme.colors.accent.opacity(0.2), radius: 10)
            }
        }
    }
}
