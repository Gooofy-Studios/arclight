import Shared
import SwiftUI

struct SubtitleSettingsView: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.subtitleStyle) }) { store in
            SubtitleSettingsContent(store: store)
        }
    }
}

private struct SubtitleSettingsContent: View {
    let store: SubtitleStyleStore
    @State private var picksPosition = false

    private var style: SubtitleStyle { store.state }
    private var options: PlaybackSettingsViewModel { store.viewModel }

    var body: some View {
        SettingsPage(title: "Subtitles") {
            SubtitlePreviews(store: store)
            SettingsGroup(header: "Text") {
                ListRow(title: "Size", showsChevron: false, leading: { EmptyView() }) {
                    SizeSlider(sizes: options.subtitleSizes, selection: binding(\.size) { style.with(size: $0) })
                }
                ListDivider()
                ListRow(title: "Color", showsChevron: false, leading: { EmptyView() }) {
                    ColorSwatches(
                        options: options.subtitleColors,
                        selection: binding(\.color) { style.with(color: $0) },
                        rgb: { Int($0.rgb) },
                        label: { $0.label }
                    )
                }
            }
            SettingsGroup(header: "Background") {
                ListRow(title: "Style", showsChevron: false, leading: { EmptyView() }) {
                    SegmentedControl(
                        options: options.subtitleBackgrounds.map { (value: $0, label: $0.label) },
                        selection: binding(\.background) { style.with(background: $0) },
                        fillsWidth: false,
                        style: .compact
                    )
                }
                if style.background == .box {
                    ListDivider()
                    ListRow(title: "Opacity", showsChevron: false, leading: { EmptyView() }) {
                        StepSlider(
                            steps: options.subtitleOpacities,
                            selection: binding(\.boxOpacity) { style.with(boxOpacity: $0) },
                            label: "Opacity",
                            valueLabel: { $0.label }
                        )
                    }
                }
            }
            SettingsGroup(footer: SubtitleStyleLabelsKt.SUBTITLE_IMAGE_NOTE) {
                Button { picksPosition = true } label: {
                    ListRow(title: "Position", value: style.position.label, leading: { EmptyView() }, trailing: { EmptyView() })
                }
                .buttonStyle(.plain)
            }
        }
        .bottomSheet(isPresented: $picksPosition) {
            let positions = options.subtitlePositions
            PickerSheet(title: "Position", options: positions.map { PickerOption(title: $0.label, isSelected: $0 == style.position) }) { index in
                select(style.with(position: positions[index]))
                picksPosition = false
            }
        }
    }

    private func binding<Value>(_ value: KeyPath<SubtitleStyle, Value>, change: @escaping (Value) -> SubtitleStyle) -> Binding<Value> {
        Binding(get: { style[keyPath: value] }, set: { select(change($0)) })
    }

    private func select(_ style: SubtitleStyle) {
        options.onAction(action: PlaybackSettingsActionSelectSubtitleStyle(style: style))
    }
}
