import SwiftUI

struct DiagnosticsOverlay: View {
    let diagnostics: PlaybackDiagnostics
    let error: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let error {
                Text(error).foregroundStyle(.red)
            }
            ForEach(diagnostics.rows) { row in
                Text("\(row.label): ").bold() + Text(row.value)
            }
        }
        .font(.system(size: 11, design: .monospaced))
        .foregroundStyle(.white)
        .padding(8)
        .background(.black.opacity(0.6), in: RoundedRectangle(cornerRadius: 8))
        .frame(maxWidth: 560, alignment: .leading)
        .textSelection(.enabled)
    }
}
