import Shared
import SwiftUI

struct SeekPreview: View {
    static var width: CGFloat { 168 }

    let trickplay: Trickplay
    let seconds: Double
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
        UIImage(data: Data(trickplay.frame(index: trickplay.frameIndexAt(seconds: seconds))))
    }
}

private extension Data {
    init(_ bytes: KotlinByteArray) {
        self.init((0..<bytes.size).map { UInt8(bitPattern: bytes.get(index: $0)) })
    }
}
