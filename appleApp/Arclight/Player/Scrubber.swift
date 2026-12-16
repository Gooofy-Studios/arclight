import SwiftUI

struct Scrubber: View {
    @Binding var value: Double
    let range: ClosedRange<Double>
    var buffered: Double = 0
    let onEditingChanged: (Bool) -> Void
    @State private var isDragging = false
    @Environment(\.theme) private var theme
    @Environment(\.isEnabled) private var isEnabled

    private static var trackHeight: CGFloat { 5 }
    private static var thumbSize: CGFloat { 15 }

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            let position = width * fraction
            ZStack(alignment: .leading) {
                Capsule().fill(.white.opacity(0.22)).frame(height: Self.trackHeight)
                Capsule().fill(.white.opacity(0.42)).frame(width: width * fraction(of: buffered), height: Self.trackHeight)
                Capsule().fill(theme.colors.accent).frame(width: position, height: Self.trackHeight)
                Circle()
                    .fill(.white)
                    .frame(width: Self.thumbSize, height: Self.thumbSize)
                    .scaleEffect(isDragging ? 1.3 : 1)
                    .offset(x: position - Self.thumbSize / 2)
            }
            .frame(maxHeight: .infinity)
            .contentShape(.rect)
            .gesture(drag(width: width))
        }
        .frame(height: 32)
        .opacity(isEnabled ? 1 : 0.5)
        .accessibilityElement()
        .accessibilityLabel("Playback position")
        .accessibilityValue(Duration.seconds(value).formatted(.time(pattern: .hourMinuteSecond)))
    }

    private var fraction: CGFloat {
        fraction(of: value)
    }

    private func fraction(of time: Double) -> CGFloat {
        let span = range.upperBound - range.lowerBound
        return span > 0 ? CGFloat((time - range.lowerBound) / span).clamped : 0
    }

    private func drag(width: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 0)
            .onChanged { gesture in
                if !isDragging {
                    isDragging = true
                    onEditingChanged(true)
                }
                let fraction = (gesture.location.x / max(width, 1)).clamped
                value = range.lowerBound + Double(fraction) * (range.upperBound - range.lowerBound)
            }
            .onEnded { _ in
                isDragging = false
                onEditingChanged(false)
            }
    }
}

private extension CGFloat {
    var clamped: CGFloat { Swift.min(Swift.max(self, 0), 1) }
}
