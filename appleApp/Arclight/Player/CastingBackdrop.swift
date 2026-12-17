import Shared
import SwiftUI

struct CastingBackdrop: View {
    private static var blurRadius: CGFloat { 30 }

    let item: MediaItem

    var body: some View {
        Color.black
            .overlay {
                AsyncImage(url: (item.backdropUrl ?? item.thumbUrl).flatMap(URL.init(string:))) { image in
                    image.resizable().scaledToFill().blur(radius: Self.blurRadius)
                } placeholder: {
                    Color.black
                }
            }
            .overlay(Color.black.opacity(0.55))
            .clipped()
    }
}
