import Foundation

enum DiagnosticsLog {
    private static let url = URL.documentsDirectory.appending(path: "diagnostics.log")

    static func append(time: Double, _ diagnostics: PlaybackDiagnostics) {
        let rows = diagnostics.rows.map { "  \($0.label): \($0.value)" }.joined(separator: "\n")
        write(String(format: "t=%.2f\n", time) + rows + "\n")
    }

    static func append(_ line: String) {
        write(line + "\n")
    }

    private static func write(_ text: String) {
        guard let handle = try? FileHandle(forWritingTo: url) else {
            try? text.write(to: url, atomically: true, encoding: .utf8)
            return
        }
        handle.seekToEndOfFile()
        handle.write(Data(text.utf8))
        try? handle.close()
    }
}
