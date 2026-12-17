import Foundation

public struct MediaInput {
    let url: URL
    let headers: [String: String]
    let downloadsWholeFile: Bool

    public init(url: URL, headers: [String: String], downloadsWholeFile: Bool = true) {
        self.url = url
        self.headers = headers
        self.downloadsWholeFile = downloadsWholeFile
    }

    var displayName: String {
        url.deletingPathExtension().lastPathComponent
    }
}
