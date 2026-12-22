import Shared
import SwiftUI

struct SeekPreview: View {
    static var width: CGFloat { 168 }

    let trickplay: Trickplay
    let seconds: Double
    @State private var images = PreviewImages()
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.xxs) {
            frame
            Text(playbackTimestamp(seconds)).textStyle(.caption).monospacedDigit()
        }
        .fixedSize()
        .allowsHitTesting(false)
    }

    private var frame: some View {
        Color.black
            .frame(width: Self.width, height: Self.width * 9 / 16)
            .overlay {
                if let image {
                    Image(uiImage: image).resizable().scaledToFill()
                }
            }
            .clipShape(.rect(cornerRadius: Radius.s))
            .overlay(RoundedRectangle(cornerRadius: Radius.s).stroke(theme.colors.accentBright.opacity(0.7), lineWidth: 1))
    }

    private var image: UIImage? {
        let frame = trickplay.frameAt(seconds: seconds)
        guard let image = images.image(at: frame.imageIndex, of: trickplay) else { return nil }
        return frame.crop.map(image.cropped) ?? image
    }
}

private final class PreviewImages {
    private var latest: (trickplay: Trickplay, index: Int32, image: UIImage?)?

    func image(at index: Int32, of trickplay: Trickplay) -> UIImage? {
        if let latest, latest.trickplay === trickplay, latest.index == index { return latest.image }
        let image = trickplay.image(index: index).flatMap { UIImage(data: Data($0)) }
        latest = (trickplay, index, image)
        return image
    }
}

private extension UIImage {
    func cropped(to crop: FrameCrop) -> UIImage {
        let rect = CGRect(x: Int(crop.x), y: Int(crop.y), width: Int(crop.width), height: Int(crop.height))
        return cgImage?.cropping(to: rect).map { UIImage(cgImage: $0) } ?? self
    }
}

private extension Data {
    init(_ bytes: KotlinByteArray) {
        self.init((0..<bytes.size).map { UInt8(bitPattern: bytes.get(index: $0)) })
    }
}
