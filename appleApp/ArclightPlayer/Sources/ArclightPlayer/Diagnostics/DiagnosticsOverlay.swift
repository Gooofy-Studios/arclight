import SwiftUI

public struct DiagnosticsOverlay: View {
    private let rows: [PlaybackDiagnostics.Row]
    private let error: String?

    public init(rows: [PlaybackDiagnostics.Row], error: String?) {
        self.rows = rows
        self.error = error
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let error {
                Text(error).foregroundStyle(.red)
            }
            ForEach(rows) { row in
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
