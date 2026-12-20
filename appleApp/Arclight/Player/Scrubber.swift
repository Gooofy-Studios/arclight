import SwiftUI

struct Scrubber: View {
    @Binding var value: Double
    let range: ClosedRange<Double>
    var buffered: Double = 0
    let onEditingChanged: (Bool) -> Void
    @State private var isDragging = false
    @Environment(\.isEnabled) private var isEnabled

    private static var trackHeight: CGFloat { 3 }
    private static var knobSize: CGFloat { 12 }
    private static var scrubbingKnobSize: CGFloat { 18 }

    var body: some View {
        GeometryReader { proxy in
            Filament(fraction: fraction(of: value), thickness: Self.trackHeight, buffered: fraction(of: buffered), tipSize: isDragging ? Self.scrubbingKnobSize : Self.knobSize)
                .animation(.snappy(duration: 0.15), value: isDragging)
                .frame(maxHeight: .infinity)
                .contentShape(.rect)
                .gesture(drag(width: proxy.size.width))
        }
        .frame(height: 32)
        .opacity(isEnabled ? 1 : 0.5)
        .accessibilityElement()
        .accessibilityLabel("Playback position")
        .accessibilityValue(Duration.seconds(value).formatted(.time(pattern: .hourMinuteSecond)))
    }

    private func fraction(of time: Double) -> Double {
        let span = range.upperBound - range.lowerBound
        return span > 0 ? (time - range.lowerBound) / span : 0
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
