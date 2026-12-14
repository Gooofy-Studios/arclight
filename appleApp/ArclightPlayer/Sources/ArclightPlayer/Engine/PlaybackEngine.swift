import Combine

@MainActor
public protocol PlaybackEngine: ObservableObject {
    var currentTime: Double { get }
    var duration: Double { get }
    var isPlaying: Bool { get }
    var isLoading: Bool { get }
    var errorMessage: String? { get }
    var playbackTime: Double { get }
    var diagnosticRows: [PlaybackDiagnostics.Row] { get }

    func togglePlayback()
    func seek(to seconds: Double)
    func close()
}
