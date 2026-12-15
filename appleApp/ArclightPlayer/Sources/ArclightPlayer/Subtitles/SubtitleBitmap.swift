import CFFmpeg
import CoreGraphics
import Foundation

enum SubtitleBitmap {
    static func make(_ rect: UnsafeMutablePointer<AVSubtitleRect>) -> ImageSubtitle.Bitmap? {
        let rect = rect.pointee
        guard rect.type == SUBTITLE_BITMAP, rect.w > 0, rect.h > 0, let indices = rect.data.0, let palette = rect.data.1 else { return nil }
        let colors = UnsafeRawPointer(palette).withMemoryRebound(to: UInt32.self, capacity: Int(rect.nb_colors)) { argb in
            (0..<Int(rect.nb_colors)).map { premultiplied(argb[$0]) }
        }
        let width = Int(rect.w), height = Int(rect.h), stride = Int(rect.linesize.0)
        var pixels = [UInt32](repeating: 0, count: width * height)
        pixels.withUnsafeMutableBufferPointer { output in
            for y in 0..<height {
                for x in 0..<width {
                    let index = Int(indices[y * stride + x])
                    output[y * width + x] = index < colors.count ? colors[index] : 0
                }
            }
        }
        return image(pixels, width: width, height: height).map {
            ImageSubtitle.Bitmap(image: $0, rect: CGRect(x: Int(rect.x), y: Int(rect.y), width: width, height: height))
        }
    }

    private static func premultiplied(_ argb: UInt32) -> UInt32 {
        let alpha = argb >> 24
        let channel = { (shift: UInt32) in ((argb >> shift) & 0xFF) * alpha / 0xFF }
        return alpha << 24 | channel(16) << 16 | channel(8) << 8 | channel(0)
    }

    private static func image(_ pixels: [UInt32], width: Int, height: Int) -> CGImage? {
        guard let provider = CGDataProvider(data: pixels.withUnsafeBytes { Data($0) } as CFData) else { return nil }
        return CGImage(
            width: width,
            height: height,
            bitsPerComponent: 8,
            bitsPerPixel: 32,
            bytesPerRow: width * 4,
            space: CGColorSpace(name: CGColorSpace.sRGB)!,
            bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue),
            provider: provider,
            decode: nil,
            shouldInterpolate: true,
            intent: .defaultIntent
        )
    }
}
