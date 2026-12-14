import SwiftUI

private let defaultLineHeight: CGFloat = 1.2

extension Font {
    static func token(_ token: TextToken) -> Font {
        .custom(token.fontFamily, size: token.size).weight(token.weight)
    }
}

extension View {
    func textStyle(_ token: TextToken) -> some View {
        font(.token(token)).lineSpacing(max(0, token.size * (token.lineHeight - defaultLineHeight)))
    }
}
