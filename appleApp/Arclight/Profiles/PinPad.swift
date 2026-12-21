import Shared
import SwiftUI

private let keySize: CGFloat = 76

struct PinPad: View {
    let digits: Int32
    let onDigit: (Int32) -> Void
    let onDelete: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.xxl) {
            HStack(spacing: 20) {
                ForEach(0..<Int(PinViewModelKt.PIN_LENGTH), id: \.self) { index in
                    Circle()
                        .fill(index < digits ? theme.colors.ringMark : .clear)
                        .overlay(Circle().stroke(index < digits ? .clear : theme.colors.text.opacity(0.27), lineWidth: 2))
                        .frame(width: 18, height: 18)
                        .bulbGlow(theme.colors.accentBright, isLit: index < digits)
                }
            }
            Grid(horizontalSpacing: 20, verticalSpacing: 16) {
                ForEach([[1, 2, 3], [4, 5, 6], [7, 8, 9]], id: \.self) { row in
                    GridRow { ForEach(row, id: \.self) { key($0) } }
                }
                GridRow {
                    Color.clear.frame(width: keySize, height: keySize)
                    key(0)
                    Button(action: onDelete) {
                        IconImage(.backspace, size: 26).frame(width: keySize, height: keySize).contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Delete")
                }
            }
        }
    }

    private func key(_ digit: Int) -> some View {
        Button { onDigit(Int32(digit)) } label: {
            Text("\(digit)")
                .font(.custom(TextToken.largeTitle.fontFamily, size: 30))
                .frame(width: keySize, height: keySize)
                .background(theme.colors.surface, in: Circle())
                .overlay(Circle().stroke(theme.colors.line, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}
