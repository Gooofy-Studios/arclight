import Shared
import SwiftUI

extension SubtitleStyle {
    func with(
        size: SubtitleSize? = nil,
        color: SubtitleColor? = nil,
        background: SubtitleBackground? = nil,
        boxOpacity: SubtitleOpacity? = nil,
        position: SubtitlePosition? = nil
    ) -> SubtitleStyle {
        doCopy(
            size: size ?? self.size,
            color: color ?? self.color,
            background: background ?? self.background,
            boxOpacity: boxOpacity ?? self.boxOpacity,
            position: position ?? self.position
        )
    }
}

struct SizeSlider: View {
    let sizes: [SubtitleSize]
    @Binding var selection: SubtitleSize
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.xs) {
            letter(size: 12)
            StepSlider(steps: sizes, selection: $selection, label: "Size", valueLabel: { $0.label })
            letter(size: 19)
        }
    }

    private func letter(size: CGFloat) -> some View {
        Text("A").font(.custom(TextToken.body.fontFamily, size: size)).foregroundStyle(theme.colors.muted).fixedSize()
    }
}

struct PositionSlider: View {
    @Binding var selection: SubtitlePosition
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: Space.xs) {
            StepSlider(steps: SubtitlePosition.companion.options, selection: $selection, label: "Position", valueLabel: { $0.label })
            Text(selection.label)
                .font(.custom(TextToken.body.fontFamily, size: 13))
                .monospacedDigit()
                .lineLimit(1)
                .fixedSize()
                .foregroundStyle(theme.colors.muted)
                .frame(width: 44, alignment: .trailing)
                .accessibilityHidden(true)
        }
    }
}

struct StepSlider<Value: Hashable>: View {
    private static var width: CGFloat { 120 }
    private static var knob: CGFloat { 24 }
    private static var notch: CGFloat { 4 }

    let steps: [Value]
    @Binding var selection: Value
    let label: String
    let valueLabel: (Value) -> String
    @Environment(\.theme) private var theme

    private var index: Int { steps.firstIndex(of: selection) ?? 0 }
    private var fraction: CGFloat { steps.count > 1 ? CGFloat(index) / CGFloat(steps.count - 1) : 0 }
    private var knobOffset: CGFloat { (Self.width - Self.knob) * fraction }

    var body: some View {
        ZStack(alignment: .leading) {
            Capsule().fill(theme.colors.raised).frame(height: 6)
            Capsule().fill(theme.colors.accent).frame(width: knobOffset + Self.knob / 2, height: 6)
            ForEach(steps.indices, id: \.self) { step in
                Circle()
                    .fill(step <= index ? theme.colors.onAccent : theme.colors.muted)
                    .frame(width: Self.notch, height: Self.notch)
                    .offset(x: notchOffset(step))
            }
            Circle()
                .fill(.white)
                .frame(width: Self.knob, height: Self.knob)
                .shadow(color: theme.colors.shadow, radius: 3, y: 2)
                .offset(x: knobOffset)
        }
        .frame(width: Self.width, height: Self.knob)
        .contentShape(.rect)
        .gesture(DragGesture(minimumDistance: 0).onChanged { select(at: $0.location.x) })
        .animation(.snappy(duration: 0.2), value: index)
        .accessibilityElement()
        .accessibilityLabel(label)
        .accessibilityValue(valueLabel(selection))
        .accessibilityAdjustableAction { direction in
            let step = direction == .increment ? 1 : -1
            selection = steps[min(max(index + step, 0), steps.count - 1)]
        }
    }

    private func notchOffset(_ step: Int) -> CGFloat {
        let travel = Self.width - Self.knob
        let fraction = steps.count > 1 ? CGFloat(step) / CGFloat(steps.count - 1) : 0
        return Self.knob / 2 + travel * fraction - Self.notch / 2
    }

    private func select(at x: CGFloat) {
        guard steps.count > 1 else { return }
        let travel = (x - Self.knob / 2) / (Self.width - Self.knob)
        let step = Int((min(max(travel, 0), 1) * CGFloat(steps.count - 1)).rounded())
        if steps[step] != selection { selection = steps[step] }
    }
}

struct ColorSwatches<Value: Hashable>: View {
    let options: [Value]
    @Binding var selection: Value
    let rgb: (Value) -> Int
    let label: (Value) -> String

    var body: some View {
        HStack(spacing: 10) {
            ForEach(options, id: \.self) { option in
                Button { selection = option } label: { ColorSwatch(color: Color(rgb: rgb(option)), isSelected: option == selection) }
                    .buttonStyle(.plain)
                    .accessibilityLabel(label(option))
                    .accessibilityAddTraits(option == selection ? .isSelected : [])
            }
        }
    }
}

struct ColorSwatch: View {
    let color: Color
    let isSelected: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        Circle()
            .fill(color)
            .frame(width: 28, height: 28)
            .overlay(Circle().strokeBorder(Color.white.opacity(0.2)))
            .padding(4)
            .overlay(Circle().stroke(isSelected ? theme.colors.accent : Color.clear, lineWidth: 2))
    }
}
