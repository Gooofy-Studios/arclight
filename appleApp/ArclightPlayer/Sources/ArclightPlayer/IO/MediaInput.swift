import Foundation

public struct MediaInput {
    let url: URL
    let headers: [String: String]
    let bufferBytes: Int64?

    public init(url: URL, headers: [String: String], bufferBytes: Int64?) {
        self.url = url
        self.headers = headers
        self.bufferBytes = bufferBytes
    }

    var displayName: String {
        url.deletingPathExtension().lastPathComponent
    }
}
