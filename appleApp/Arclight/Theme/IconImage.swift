import SwiftUI

struct IconImage: View {
    let icon: ArclightIcon
    var size: CGFloat = Control.icon

    init(_ icon: ArclightIcon, size: CGFloat = Control.icon) {
        self.icon = icon
        self.size = size
    }

    var body: some View {
        Image(icon.assetName)
            .renderingMode(.template)
            .resizable()
            .scaledToFit()
            .frame(width: size, height: size)
    }
}
