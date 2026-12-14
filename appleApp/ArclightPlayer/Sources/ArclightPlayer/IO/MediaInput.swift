import Foundation

public struct MediaInput {
    let url: URL
    let headers: [String: String]

    public init(url: URL, headers: [String: String]) {
        self.url = url
        self.headers = headers
    }

    var displayName: String {
        url.deletingPathExtension().lastPathComponent
    }
}
