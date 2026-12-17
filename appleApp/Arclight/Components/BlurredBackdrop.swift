import SwiftUI

struct BlurredBackdrop: View {
    let imageUrl: String?
    @Environment(\.theme) private var theme

    var body: some View {
        AsyncImage(url: imageUrl.flatMap(URL.init(string:))) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            Color.clear
        }
        .frame(height: 470)
        .blur(radius: 28)
        .opacity(0.7)
        .overlay(LinearGradient(colors: [theme.colors.bg.opacity(0.2), theme.colors.bg], startPoint: .top, endPoint: .bottom))
        .clipped()
        .ignoresSafeArea()
    }
}
