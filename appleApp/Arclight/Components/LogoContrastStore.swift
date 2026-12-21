import Shared
import UIKit

enum LogoContrastStore {
    nonisolated(unsafe) private static let readableLogos = NSCache<NSString, UIImage>()

    static func cached(_ url: String, on background: UIColor) -> UIImage? {
        readableLogos.object(forKey: key(url, background))
    }

    static func readable(_ logo: UIImage, url: String, on background: UIColor) async -> UIImage {
        if let cached = cached(url, on: background) { return cached }
        let backgroundArgb = background.argb
        let readable = await Task.detached(priority: .userInitiated) { recolored(logo, backgroundArgb: backgroundArgb) ?? logo }.value
        readableLogos.setObject(readable, forKey: key(url, background))
        return readable
    }

    private static func key(_ url: String, _ background: UIColor) -> NSString {
        "\(url)#\(background.argb)" as NSString
    }

    nonisolated private static func recolored(_ logo: UIImage, backgroundArgb: Int32) -> UIImage? {
        guard let source = logo.cgImage, let context = bitmapContext(width: source.width, height: source.height) else { return nil }
        context.draw(source, in: CGRect(x: 0, y: 0, width: source.width, height: source.height))
        guard let bytes = context.data?.assumingMemoryBound(to: UInt8.self),
              let readable = LogoContrast.shared.readable(argbPixels: straightPixels(bytes, in: context), backgroundArgb: backgroundArgb) else { return nil }
        write(readable, to: bytes, in: context)
        return context.makeImage().map { UIImage(cgImage: $0) }
    }

    nonisolated private static func bitmapContext(width: Int, height: Int) -> CGContext? {
        CGContext(
            data: nil,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: width * 4,
            space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        )
    }

    nonisolated private static func straightPixels(_ bytes: UnsafeMutablePointer<UInt8>, in context: CGContext) -> KotlinIntArray {
        let count = context.width * context.height
        let pixels = KotlinIntArray(size: Int32(count))
        for index in 0..<count {
            let pixel = bytes + index * 4
            let alpha = Int32(pixel[3])
            guard alpha > 0 else { continue }
            let straight = { (channel: UInt8) in min(Int32(channel) * 255 / alpha, 255) }
            let argb = Int32(bitPattern: UInt32(alpha) << 24) | straight(pixel[0]) << 16 | straight(pixel[1]) << 8 | straight(pixel[2])
            pixels.set(index: Int32(index), value: argb)
        }
        return pixels
    }

    nonisolated private static func write(_ pixels: KotlinIntArray, to bytes: UnsafeMutablePointer<UInt8>, in context: CGContext) {
        for index in 0..<(context.width * context.height) {
            let pixel = bytes + index * 4
            let alpha = Int32(pixel[3])
            guard alpha > 0 else { continue }
            let argb = pixels.get(index: Int32(index))
            let premultiplied = { (shift: Int32) in UInt8(((argb >> shift) & 0xFF) * alpha / 255) }
            pixel[0] = premultiplied(16)
            pixel[1] = premultiplied(8)
            pixel[2] = premultiplied(0)
        }
    }
}

private extension UIColor {
    var argb: Int32 {
        var red: CGFloat = 0, green: CGFloat = 0, blue: CGFloat = 0, alpha: CGFloat = 0
        getRed(&red, green: &green, blue: &blue, alpha: &alpha)
        let byte = { (channel: CGFloat) in Int32((min(max(channel, 0), 1) * 255).rounded()) }
        return Int32(bitPattern: 0xFF00_0000) | byte(red) << 16 | byte(green) << 8 | byte(blue)
    }
}
