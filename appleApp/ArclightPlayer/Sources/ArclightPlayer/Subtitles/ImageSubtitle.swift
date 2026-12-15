import CoreGraphics

public struct ImageSubtitle {
    public struct Bitmap {
        public let image: CGImage
        public let rect: CGRect
    }

    let start: Double
    let end: Double?
    public let canvas: CGSize
    public let bitmaps: [Bitmap]
}
