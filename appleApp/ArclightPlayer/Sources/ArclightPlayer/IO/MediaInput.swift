import Foundation

public enum MediaInput {
    case file(URL)
    case http(URL, headers: [String: String])

    var displayName: String {
        switch self {
        case .file(let url): url.lastPathComponent
        case .http(let url, _): url.deletingPathExtension().lastPathComponent
        }
    }
}
