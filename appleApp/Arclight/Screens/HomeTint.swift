import Shared
import SwiftUI

@Observable
final class HomeTint {
    var color: Color?
}

struct PageTint: View {
    let tint: HomeTint
    @Environment(\.theme) private var theme

    private static var darkStrength: Double { 0.32 }
    private static var lightStrength: Double { 0.2 }

    var body: some View {
        (tint.color ?? .clear)
            .opacity(theme.isDark ? Self.darkStrength : Self.lightStrength)
            .ignoresSafeArea()
            .allowsHitTesting(false)
    }
}

enum ArtworkTintStore {
    @MainActor private static var tints: [String: Color] = [:]

    @MainActor static func tint(for url: String) async -> Color? {
        if let tint = tints[url] { return tint }
        guard let image = await ImageStore.shared.image(url, maxPixelSize: samplePixelSize),
              let pixels = samplePixels(of: image),
              let argb = ArtworkTint.shared.of(argbPixels: pixels) else { return nil }
        let tint = Color(argb: Int(argb.int32Value))
        tints[url] = tint
        return tint
    }

    private static let samplePixelSize = 64

    private static func samplePixels(of image: UIImage) -> KotlinIntArray? {
        guard let cgImage = image.cgImage else { return nil }
        let side = Int(ArtworkTint.shared.SAMPLE_SIZE)
        var bytes = [UInt8](repeating: 0, count: side * side * 4)
        let drawn = bytes.withUnsafeMutableBytes { buffer in
            guard let context = CGContext(
                data: buffer.baseAddress,
                width: side,
                height: side,
                bitsPerComponent: 8,
                bytesPerRow: side * 4,
                space: CGColorSpaceCreateDeviceRGB(),
                bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
            ) else { return false }
            context.interpolationQuality = .medium
            context.draw(cgImage, in: CGRect(x: 0, y: 0, width: side, height: side))
            return true
        }
        guard drawn else { return nil }
        let pixels = KotlinIntArray(size: Int32(side * side))
        for index in 0..<(side * side) {
            let red = Int32(bytes[index * 4]), green = Int32(bytes[index * 4 + 1]), blue = Int32(bytes[index * 4 + 2])
            pixels.set(index: Int32(index), value: Int32(bitPattern: 0xFF00_0000) | red << 16 | green << 8 | blue)
        }
        return pixels
    }
}

private extension Color {
    init(argb: Int) {
        self.init(
            red: Double((argb >> 16) & 0xFF) / 255,
            green: Double((argb >> 8) & 0xFF) / 255,
            blue: Double(argb & 0xFF) / 255
        )
    }
}
