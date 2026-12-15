import Shared
import SwiftUI

struct SeekPreview: View {
    static var width: CGFloat { 168 }

    let trickplay: Trickplay
    let seconds: Double

    var body: some View {
        VStack(spacing: Space.xxs) {
            frame
            Text(playbackTimestamp(seconds)).textStyle(.caption).monospacedDigit()
        }
        .frame(width: Self.width)
        .allowsHitTesting(false)
    }

    private var frame: some View {
        Color.black
            .aspectRatio(16 / 9, contentMode: .fit)
            .overlay {
                if let image {
                    Image(uiImage: image).resizable().scaledToFill()
                }
            }
            .clipShape(.rect(cornerRadius: Radius.s))
            .overlay(RoundedRectangle(cornerRadius: Radius.s).stroke(.white.opacity(0.6), lineWidth: 1))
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
