import Shared
import SwiftUI

typealias SubtitleStyleStore = ViewModelStore<PlaybackSettingsViewModel, SubtitleStyle>

struct SubtitlePreviews: View {
    let store: SubtitleStyleStore
    @State private var screen = PlayerScreenShape.withoutSafeArea
    @Environment(\.windowLayout) private var layout

    var body: some View {
        Group {
            if layout.tier >= .medium {
                HStack(alignment: .top, spacing: Space.l) { PreviewSections(store: store, screen: screen, isSideBySide: true) }
            } else {
                PreviewSections(store: store, screen: screen, isSideBySide: false)
            }
        }
        .onAppear { screen = .current }
    }
}

private struct PreviewSections: View {
    let store: SubtitleStyleStore
    let screen: PlayerScreenShape
    let isSideBySide: Bool
    @State private var scene: PreviewBackground
    @State private var shownGuides: Set<String>

    init(store: SubtitleStyleStore, screen: PlayerScreenShape, isSideBySide: Bool) {
        self.store = store
        self.screen = screen
        self.isSideBySide = isSideBySide
        _shownGuides = State(initialValue: Set(store.viewModel.frameGuides.value.map(\.label)))
        _scene = State(initialValue: store.viewModel.previewBackground.value)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            SettingsGroupHeader(text: "Full screen, scaled down")
            WholeScreenPreview(store: store, screen: screen, scene: $scene, shownGuides: $shownGuides)
            FrameGuideLegend(shown: shownGuides) { store.viewModel.onAction(action: PlaybackSettingsActionToggleFrameGuide(guide: $0.guide)) }
        }
        VStack(alignment: .leading, spacing: Space.xs) {
            SettingsGroupHeader(text: "Close-up, real size")
            ActualSizePreview(store: store, screen: screen, matchesWholeScreen: isSideBySide, scene: $scene)
            SettingsGroupFooter(text: "Text appears at the same size as in the player on this device.")
        }
        .task {
            for await guides in store.viewModel.frameGuides { shownGuides = Set(guides.map(\.label)) }
        }
        .onChange(of: scene) { store.viewModel.onAction(action: PlaybackSettingsActionSelectPreviewBackground(background: scene)) }
    }
}

private struct GuideLine: Hashable {
    let guide: FrameGuide
    let label: String
    let ratio: Double
    let rgb: Int

    static let all = FrameGuide.allCases.map { GuideLine(guide: $0, label: $0.label, ratio: $0.ratio, rgb: Int($0.rgb)) }

    static func shown(in labels: Set<String>) -> [GuideLine] {
        all.filter { labels.contains($0.label) }
    }
}

private let previewMaxWidth: CGFloat = 480
private let previewRadius: CGFloat = 24
private let screenInset = Space.s

private struct WholeScreenPreview: View {
    private static var guideWidth: CGFloat { 1.5 }

    let store: SubtitleStyleStore
    let screen: PlayerScreenShape
    @Binding var scene: PreviewBackground
    @Binding var shownGuides: Set<String>

    var body: some View {
        GeometryReader { proxy in
            FrameGuideOutlines(guides: GuideLine.shown(in: shownGuides), lineWidth: Self.guideWidth)
            PlayerScreenCaptions(style: store.state, screen: screen, bottomInset: store.state.position.bottomInset(screen: screen.size, safeBottom: screen.safeArea.bottom))
                .scaleEffect(scale(toFit: proxy.size.width), anchor: .topLeading)
                .allowsHitTesting(false)
        }
        .aspectRatio(screen.aspectRatio, contentMode: .fit)
        .padding(screenInset)
        .background(Color(rgb: Int(scene.rgb)))
        .previewFrame(scene: $scene)
    }

    private func scale(toFit width: CGFloat) -> CGFloat {
        screen.size.width > 0 ? width / screen.size.width : 0
    }
}

private struct ActualSizePreview: View {
    private static var visibleHeight: CGFloat { 0.5 }

    let store: SubtitleStyleStore
    let screen: PlayerScreenShape
    let matchesWholeScreen: Bool
    @Binding var scene: PreviewBackground

    var body: some View {
        Color.clear
            .previewSize(screen: screen, matchesWholeScreen: matchesWholeScreen, visibleHeight: Self.visibleHeight)
            .background(Color(rgb: Int(scene.rgb)))
            .overlay(alignment: .bottom) {
                PlayerScreenCaptions(style: store.state, screen: screen, bottomInset: SubtitleInset.resting)
                    .allowsHitTesting(false)
            }
            .previewFrame(scene: $scene)
    }
}

private extension View {
    @ViewBuilder
    func previewSize(screen: PlayerScreenShape, matchesWholeScreen: Bool, visibleHeight: CGFloat) -> some View {
        if matchesWholeScreen {
            aspectRatio(screen.aspectRatio, contentMode: .fit).padding(screenInset)
        } else {
            frame(height: screen.size.height * visibleHeight)
        }
    }

    func previewFrame(scene: Binding<PreviewBackground>) -> some View {
        clipShape(.rect(cornerRadius: previewRadius))
            .accessibilityHidden(true)
            .overlay(alignment: .topTrailing) { PreviewBackgroundToggle(scene: scene) }
            .frame(maxWidth: previewMaxWidth)
            .frame(maxWidth: .infinity)
    }
}

private struct PlayerScreenCaptions: View {
    let style: SubtitleStyle
    let screen: PlayerScreenShape
    let bottomInset: CGFloat

    var body: some View {
        CaptionLayer(
            cues: [SubtitleStyleLabelsKt.subtitlePreviewCue],
            style: style,
            topInset: SubtitleInset.resting,
            bottomInset: bottomInset
        )
        .padding(screen.safeArea)
        .frame(width: screen.size.width, height: screen.size.height)
    }
}

private struct FrameGuideOutlines: View {
    let guides: [GuideLine]
    let lineWidth: CGFloat

    var body: some View {
        GeometryReader { proxy in
            ZStack {
                ForEach(guides, id: \.label) { guide in
                    let fitted = FrameGuideKt.fitFrame(ratio: guide.ratio, width: Double(proxy.size.width), height: Double(proxy.size.height))
                    Rectangle()
                        .strokeBorder(Color(rgb: guide.rgb), lineWidth: lineWidth)
                        .frame(width: CGFloat(fitted.width), height: CGFloat(fitted.height))
                }
            }
            .frame(width: proxy.size.width, height: proxy.size.height)
        }
    }
}

private struct FrameGuideLegend: View {
    let shown: Set<String>
    let onToggle: (GuideLine) -> Void

    var body: some View {
        WrapLayout(spacing: Space.xs) {
            ForEach(GuideLine.all, id: \.self) { guide in
                let isOn = shown.contains(guide.label)
                Button { onToggle(guide) } label: { FrameGuideChip(guide: guide, isOn: isOn) }
                    .buttonStyle(.plain)
                    .accessibilityLabel("\(guide.label) frame")
                    .accessibilityAddTraits(isOn ? .isSelected : [])
            }
        }
        .frame(maxWidth: previewMaxWidth)
        .frame(maxWidth: .infinity)
    }
}

private struct FrameGuideChip: View {
    let guide: GuideLine
    let isOn: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 6) {
            RoundedRectangle(cornerRadius: 1.5)
                .fill(Color(rgb: guide.rgb))
                .frame(width: 14, height: 3)
            Text(guide.label).textStyle(.caption).fontWeight(.semibold)
        }
        .foregroundStyle(isOn ? theme.colors.text : theme.colors.muted)
        .padding(.horizontal, Space.s)
        .padding(.vertical, 7)
        .background(theme.colors.surface, in: Capsule())
        .overlay(Capsule().stroke(theme.colors.line))
        .opacity(isOn ? 1 : 0.45)
    }
}

private struct PreviewBackgroundToggle: View {
    @Binding var scene: PreviewBackground
    @Environment(\.theme) private var theme

    var body: some View {
        ColorSwatches(options: PreviewBackground.allCases, selection: $scene, rgb: { Int($0.rgb) }, label: { $0.label })
            .padding(Space.xxs)
            .background(theme.colors.surface.opacity(0.85), in: .capsule)
            .padding(Space.s)
    }
}

private struct PlayerScreenShape {
    let size: CGSize
    let safeArea: EdgeInsets

    var aspectRatio: CGFloat { size.width / size.height }

    static var withoutSafeArea: PlayerScreenShape { shape(insets: .zero) }

    static var current: PlayerScreenShape { shape(insets: windowScene?.keyWindow?.safeAreaInsets ?? .zero) }

    private static var windowScene: UIWindowScene? {
        UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
    }

    private static func shape(insets: UIEdgeInsets) -> PlayerScreenShape {
        let bounds = windowScene?.screen.bounds.size ?? .zero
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
