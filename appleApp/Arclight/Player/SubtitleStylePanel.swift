import Shared
import SwiftUI

struct SubtitleStylePanel: View {
    let context: PlayerContext
    let isSheet: Bool
    let onClose: () -> Void

    private var style: SubtitleStyle { context.subtitleStyle }

    var body: some View {
        PlayerPanel(title: "Subtitle style", isSheet: isSheet, onClose: onClose) {
            PanelSectionHeader(title: "Text")
            PanelControlRow(title: "Size") {
                SizeSlider(sizes: SubtitleSize.allCases, selection: binding(\.size) { style.with(size: $0) })
            }
            PanelControlRow(title: "Color") {
                ColorSwatches(
                    options: SubtitleColor.allCases,
                    selection: binding(\.color) { style.with(color: $0) },
                    rgb: { Int($0.rgb) },
                    label: { $0.label }
                )
            }
            PanelSectionHeader(title: "Background")
            PanelControlRow(title: "Style") {
                SegmentedControl(
                    options: SubtitleBackground.allCases.map { (value: $0, label: $0.label) },
                    selection: binding(\.background) { style.with(background: $0) },
                    fillsWidth: false,
                    style: .compact
                )
            }
            if style.background == .box {
                PanelControlRow(title: "Opacity") {
                    StepSlider(
                        steps: SubtitleOpacity.companion.options,
                        selection: binding(\.boxOpacity) { style.with(boxOpacity: $0) },
                        label: "Opacity",
                        valueLabel: { $0.label }
                    )
                }
            }
            PanelSectionHeader(title: "Position")
            ForEach(SubtitlePosition.allCases, id: \.self) { position in
                PanelOptionRow(title: position.label, isSelected: position == style.position) {
                    context.actions.updateSubtitleStyle(style.with(position: position))
                }
            }
        }
    }

    private func binding<Value>(_ value: KeyPath<SubtitleStyle, Value>, change: @escaping (Value) -> SubtitleStyle) -> Binding<Value> {
        Binding(get: { style[keyPath: value] }, set: { context.actions.updateSubtitleStyle(change($0)) })
    }
}
