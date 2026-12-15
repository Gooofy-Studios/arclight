public struct PlaybackDiagnostics {
    public struct Row: Identifiable {
        public let label: String
        public let value: String
        public var id: String { label }

        public init(label: String, value: String) {
            self.label = label
            self.value = value
        }
    }

    var file = ""
    var container = ""
    var video = ""
    var dolbyVisionIn = "none"
    var dolbyVisionOut = "none"
    var videoPath = ""
    var hdrFormat = ""
    var audio = "none"
    var audioPath = ""
    var network = ""
    var frameCounters = ""

    public var rows: [Row] {
        [
            Row(label: "File", value: file),
            Row(label: "Container", value: container),
            Row(label: "Video", value: video),
            Row(label: "DV in", value: dolbyVisionIn),
            Row(label: "DV out", value: dolbyVisionOut),
            Row(label: "Path", value: videoPath),
            Row(label: "HDR", value: hdrFormat),
            Row(label: "Audio", value: audio),
            Row(label: "Audio path", value: audioPath),
            Row(label: "Network", value: network),
            Row(label: "Frames", value: frameCounters),
        ].filter { !$0.value.isEmpty }
    }
}
