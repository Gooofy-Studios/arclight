import Foundation

public struct MediaInput {
    let url: URL
    let headers: [String: String]
    let bufferSeconds: Double?

    public init(url: URL, headers: [String: String], bufferSeconds: Double?) {
        self.url = url
        self.headers = headers
        self.bufferSeconds = bufferSeconds
    }

    var displayName: String {
        url.deletingPathExtension().lastPathComponent
    }
}
