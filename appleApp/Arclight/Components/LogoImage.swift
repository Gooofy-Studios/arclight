import SwiftUI

struct LogoImage: View {
    let url: String
    let maxHeight: CGFloat
    var alignment: Alignment = .center
    @State private var image: UIImage?

    var body: some View {
        Group {
            if let image {
                Image(uiImage: image).resizable().scaledToFit()
            } else {
                Color.clear
            }
        }
        .frame(maxWidth: logoMaxWidth, maxHeight: maxHeight, alignment: alignment)
        .task(id: url) { image = await ImageStore.shared.image(url, maxPixelSize: logoPixelSize) }
        .accessibilityHidden(true)
    }
}

nonisolated private let logoMaxWidth: CGFloat = 300
nonisolated private let logoPixelSize = 900
