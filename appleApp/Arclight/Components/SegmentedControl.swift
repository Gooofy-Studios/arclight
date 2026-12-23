import SwiftUI

enum SegmentedStyle { case standard, compact }

struct SegmentedControl<Value: Hashable>: View {
    let options: [(value: Value, label: String)]
    @Binding var selection: Value
    var fillsWidth = true
    var position: CGFloat?
    var style = SegmentedStyle.standard
    @State private var frames: [Int: CGRect] = [:]
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(options.enumerated()), id: \.element.value) { index, option in
                optionButton(option, at: index)
            }
        }
        .coordinateSpace(.named(Self.space))
        .onPreferenceChange(OptionFramesKey.self) { frames = $0 }
        .background(alignment: .topLeading) { pill }
        .padding(isCompact ? 4 : 5)
        .background(isCompact ? theme.colors.raised : theme.colors.surface, in: Capsule())
        .overlay(Capsule().stroke(isCompact ? .clear : theme.colors.line))
    }

    private var isCompact: Bool { style == .compact }

    private func optionButton(_ option: (value: Value, label: String), at index: Int) -> some View {
        let isSelected = option.value == selection
        return Button {
            withAnimation(.snappy) { selection = option.value }
        } label: {
            Text(option.label)
                .textStyle(isCompact ? .secondary : .bodyStrong)
                .fontWeight(.semibold)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .foregroundStyle(isSelected ? theme.colors.onAccent : theme.colors.muted)
                .frame(maxWidth: fillsWidth ? .infinity : nil)
                .padding(.horizontal, fillsWidth ? 0 : (isCompact ? 10 : Space.l))
                .padding(.vertical, isCompact ? 7 : 10)
                .background(GeometryReader { proxy in
                    Color.clear.preference(key: OptionFramesKey.self, value: [index: proxy.frame(in: .named(Self.space))])
                })
                .contentShape(Capsule())
                .pointerHighlight()
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .id(option.value)
    }

    @ViewBuilder
    private var pill: some View {
        if let frame = pillFrame {
            Capsule()
                .fill(theme.colors.accent)
                .frame(width: frame.width, height: frame.height)
                .offset(x: frame.minX, y: frame.minY)
                .animation(.snappy, value: selectedIndex)
        }
    }

    private var selectedIndex: Int? {
        options.firstIndex { $0.value == selection }
    }

    private var pillFrame: CGRect? {
        guard let target = position ?? selectedIndex.map(CGFloat.init) else { return nil }
        let clamped = min(max(target, 0), CGFloat(options.count - 1))
        let lower = Int(clamped.rounded(.down))
        guard let from = frames[lower] else { return nil }
        guard let to = frames[min(lower + 1, options.count - 1)] else { return from }
        return from.interpolated(to: to, by: clamped - CGFloat(lower))
    }

    private static var space: String { "segments" }
}

private struct OptionFramesKey: PreferenceKey {
    static let defaultValue: [Int: CGRect] = [:]

    static func reduce(value: inout [Int: CGRect], nextValue: () -> [Int: CGRect]) {
        value.merge(nextValue()) { $1 }
    }
}

private extension CGRect {
    func interpolated(to other: CGRect, by fraction: CGFloat) -> CGRect {
        CGRect(
            x: minX + (other.minX - minX) * fraction,
            y: minY + (other.minY - minY) * fraction,
            width: width + (other.width - width) * fraction,
            height: height + (other.height - height) * fraction
        )
    }
}
