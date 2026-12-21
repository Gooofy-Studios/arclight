import ImageIO
import UIKit

final class ImageStore: @unchecked Sendable {
    static let shared = ImageStore()

    private let memory: NSCache<NSString, UIImage> = {
        let cache = NSCache<NSString, UIImage>()
        cache.totalCostLimit = 200 * 1024 * 1024
        return cache
    }()

    private let session: URLSession = {
        let configuration = URLSessionConfiguration.default
        configuration.urlCache = URLCache(memoryCapacity: 32 * 1024 * 1024, diskCapacity: 1024 * 1024 * 1024, directory: cacheDirectory)
        configuration.requestCachePolicy = .returnCacheDataElseLoad
        return URLSession(configuration: configuration)
    }()

    func cached(_ url: String, maxPixelSize: Int) -> UIImage? {
        memory.object(forKey: key(url, maxPixelSize))
    }

    func image(_ url: String, maxPixelSize: Int) async -> UIImage? {
        if let image = cached(url, maxPixelSize: maxPixelSize) { return image }
        guard let address = URL(string: url),
              let (data, _) = try? await session.data(from: address),
              !Task.isCancelled,
              let image = await downsampled(data, maxPixelSize: maxPixelSize) else { return nil }
        memory.setObject(image, forKey: key(url, maxPixelSize), cost: image.byteCount)
        return image
    }

    @concurrent nonisolated private func downsampled(_ data: Data, maxPixelSize: Int) async -> UIImage? {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil) else { return nil }
        let options: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceThumbnailMaxPixelSize: maxPixelSize,
        ]
        return CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary).map(UIImage.init(cgImage:))
    }

    private func key(_ url: String, _ maxPixelSize: Int) -> NSString {
        "\(url)#\(maxPixelSize)" as NSString
    }

    private static var cacheDirectory: URL? {
        FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first?.appendingPathComponent("Images")
    }
}

private extension UIImage {
    var byteCount: Int {
        cgImage.map { $0.bytesPerRow * $0.height } ?? 0
    }
}
