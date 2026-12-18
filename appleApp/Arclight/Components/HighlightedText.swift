import Shared
import SwiftUI

struct HighlightedText: View {
    let text: String
    let match: TextMatch?
    let color: Color
    @Environment(\.theme) private var theme

    var body: some View {
        Text(attributed)
    }

    private var attributed: AttributedString {
        var string = AttributedString(text)
        string.foregroundColor = color
        if let match,
           let range = Range(NSRange(location: Int(match.start), length: Int(match.length)), in: text),
           let highlighted = Range(range, in: string) {
            string[highlighted].foregroundColor = theme.colors.accent
        }
        return string
    }
}
