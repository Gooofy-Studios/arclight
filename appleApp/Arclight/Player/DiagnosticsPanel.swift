import ArclightPlayer
import SwiftUI

struct DiagnosticsPanel: View {
    let rows: [PlaybackDiagnostics.Row]
    let error: String?
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            Text("Playback info").textStyle(.bodyStrong)
            if let error {
                Text(error).textStyle(.secondary).foregroundStyle(theme.colors.accent)
            }
            Grid(alignment: .leadingFirstTextBaseline, horizontalSpacing: Space.s, verticalSpacing: 3) {
                ForEach(rows) { row in
                    GridRow {
                        Text(row.label).textStyle(.caption).foregroundStyle(theme.colors.muted)
                        Text(row.value).textStyle(.caption).monospacedDigit()
                    }
                }
            }
        }
        .foregroundStyle(theme.colors.text)
        .padding(Space.s)
        .frame(maxWidth: 420, alignment: .leading)
        .background(.ultraThinMaterial, in: .rect(cornerRadius: Radius.l))
        .background(theme.colors.glass, in: .rect(cornerRadius: Radius.l))
        .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(theme.colors.line))
        .textSelection(.enabled)
    }
}
