import SwiftUI

struct DigitTileSize {
    let width: CGFloat
    let height: CGFloat
    let fontSize: CGFloat
}

struct RollingDigits: View {
    private static var suffixScale: CGFloat { 0.4 }

    let text: String
    let size: DigitTileSize
    @Environment(\.theme) private var theme
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        HStack(alignment: .lastTextBaseline, spacing: 4) {
            suffixLabel.padding(.trailing, 4).hidden()
            ForEach(Array(counter.enumerated()), id: \.offset) { _, character in
                if character.isNumber {
                    Text(String(character))
                        .font(font)
                        .contentTransition(.numericText())
                        .frame(width: size.width, height: size.height)
                        .background(theme.colors.surface, in: .rect(cornerRadius: 6))
                        .animation(reducesMotion ? nil : .snappy, value: character)
                } else {
                    Text(String(character)).font(font)
                }
            }
            suffixLabel.padding(.leading, 4)
        }
        .foregroundStyle(theme.colors.text)
    }

    @ViewBuilder private var suffixLabel: some View {
        if !suffix.isEmpty {
            Text(suffix)
                .font(.system(size: size.fontSize * Self.suffixScale, design: .monospaced))
                .foregroundStyle(theme.colors.muted)
        }
    }

    private var font: Font {
        .system(size: size.fontSize, design: .monospaced)
    }

    private var counter: String {
        guard let last = text.lastIndex(where: \.isNumber) else { return "" }
        return String(text[...last])
    }

    private var suffix: String {
        String(text.dropFirst(counter.count)).trimmingCharacters(in: .whitespaces)
    }
}
