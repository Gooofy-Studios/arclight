import Foundation

public final class ImageSubtitleTrack: @unchecked Sendable {
    private let lock = NSLock()
    private var subtitles: [ImageSubtitle] = []

    public func subtitle(at seconds: Double) -> ImageSubtitle? {
        lock.withLock {
            guard let index = subtitles.lastIndex(where: { $0.start <= seconds }) else { return nil }
            let subtitle = subtitles[index]
            let nextStart = index + 1 < subtitles.count ? subtitles[index + 1].start : nil
            let end = [subtitle.end, nextStart].compactMap { $0 }.min() ?? .infinity
            return seconds < end && !subtitle.bitmaps.isEmpty ? subtitle : nil
        }
    }

    func add(_ subtitle: ImageSubtitle) {
        lock.withLock {
            subtitles.removeAll { $0.start == subtitle.start }
            let index = subtitles.firstIndex { $0.start > subtitle.start } ?? subtitles.endIndex
            subtitles.insert(subtitle, at: index)
        }
    }

    func reset() {
        lock.withLock { subtitles.removeAll() }
    }
}
