import Shared
import SwiftUI

private typealias SubtitleStyleStore = ViewModelStore<PlaybackSettingsViewModel, SubtitleStyle>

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
            SubtitlePreview(store: store)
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

private extension SubtitleStyle {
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

private struct SizeSlider: View {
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

private struct StepSlider<Value: Hashable>: View {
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

private struct ColorSwatches<Value: Hashable>: View {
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

private struct ColorSwatch: View {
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

private struct SubtitlePreview: View {
    private static var radius: CGFloat { 24 }

    let store: SubtitleStyleStore
    private let screen = PlayerScreenShape.current
    @State private var width: CGFloat = 0
    @State private var scene = PreviewScene.white
    @Environment(\.theme) private var theme

    var body: some View {
        Color(rgb: scene.rgb)
            .aspectRatio(screen.size.width / screen.size.height, contentMode: .fit)
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { width = $0 }
            .overlay(alignment: .topLeading) { fullSizeScreen.scaleEffect(scale, anchor: .topLeading) }
            .clipShape(.rect(cornerRadius: Self.radius))
            .accessibilityHidden(true)
            .overlay(alignment: .topTrailing) { sceneToggle }
    }

    private var sceneToggle: some View {
        ColorSwatches(options: PreviewScene.allCases, selection: $scene, rgb: \.rgb, label: \.label)
            .padding(Space.xxs)
            .background(theme.colors.surface.opacity(0.85), in: .capsule)
            .padding(Space.s)
    }

    private var scale: CGFloat { screen.size.width > 0 ? width / screen.size.width : 0 }

    private var fullSizeScreen: some View {
        CaptionLayer(
            cues: [SubtitleStyleLabelsKt.subtitlePreviewCue],
            style: store.state,
            topInset: SubtitleInset.resting,
            bottomInset: SubtitleInset.resting
        )
        .padding(screen.safeArea)
        .frame(width: screen.size.width, height: screen.size.height)
    }
}

private enum PreviewScene: CaseIterable {
    case white, black

    var rgb: Int {
        switch self {
        case .white: 0xFFFFFF
        case .black: 0x000000
        }
    }

    var label: String {
        switch self {
        case .white: "White preview background"
        case .black: "Black preview background"
        }
    }
}

private struct PlayerScreenShape {
    let size: CGSize
    let safeArea: EdgeInsets

    static var current: PlayerScreenShape {
        let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        let bounds = scene?.screen.bounds.size ?? .zero
        let insets = scene?.keyWindow?.safeAreaInsets ?? .zero
        let landscape = CGSize(width: max(bounds.width, bounds.height), height: min(bounds.width, bounds.height))
        return PlayerScreenShape(size: landscape, safeArea: landscapeSafeArea(insets, isPortrait: bounds.height > bounds.width))
    }

    private static func landscapeSafeArea(_ insets: UIEdgeInsets, isPortrait: Bool) -> EdgeInsets {
        guard isPortrait, UIDevice.current.userInterfaceIdiom == .phone else {
            return EdgeInsets(top: 0, leading: insets.left, bottom: insets.bottom, trailing: insets.right)
        }
        return EdgeInsets(top: 0, leading: insets.top, bottom: insets.bottom, trailing: insets.top)
    }
}
