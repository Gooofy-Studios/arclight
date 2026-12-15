import Shared
import SwiftUI

struct SubtitleStyleCard: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.subtitleStyle) }) { store in
            let style = store.state
            let select = { (style: SubtitleStyle) in store.viewModel.onAction(action: PlaybackSettingsActionSelectSubtitleStyle(style: style)) }
            VStack(alignment: .leading, spacing: Space.xs) {
                FieldLabel(text: "Subtitles")
                SubtitlePreview(style: style)
                ListCard {
                    StyleRow(title: "Size", options: store.viewModel.subtitleSizes, selected: style.size, label: \.label) {
                        select(style.doCopy(size: $0, color: style.color, background: style.background, position: style.position))
                    }
                    ListDivider()
                    StyleRow(title: "Color", options: store.viewModel.subtitleColors, selected: style.color, label: \.label) {
                        select(style.doCopy(size: style.size, color: $0, background: style.background, position: style.position))
                    }
                    ListDivider()
                    StyleRow(title: "Background", options: store.viewModel.subtitleBackgrounds, selected: style.background, label: \.label) {
                        select(style.doCopy(size: style.size, color: style.color, background: $0, position: style.position))
                    }
                    ListDivider()
                    StyleRow(title: "Position", options: store.viewModel.subtitlePositions, selected: style.position, label: \.label) {
                        select(style.doCopy(size: style.size, color: style.color, background: style.background, position: $0))
                    }
                }
            }
        }
    }
}

private struct StyleRow<Option: Hashable>: View {
    let title: String
    let options: [Option]
    let selected: Option
    let label: (Option) -> String
    let onSelect: (Option) -> Void

    var body: some View {
        Menu {
            Picker(title, selection: Binding(get: { selected }, set: onSelect)) {
                ForEach(options, id: \.self) { Text(label($0)).tag($0) }
            }
        } label: {
            ListRow(title: title, value: label(selected), leading: { EmptyView() }, trailing: { EmptyView() })
        }
        .buttonStyle(.plain)
    }
}

private struct SubtitlePreview: View {
    private static var aspectRatio: CGFloat { 16 / 9 }
    private static var baseInset: CGFloat { Space.m }

    let style: SubtitleStyle
    @Environment(\.theme) private var theme

    var body: some View {
        GeometryReader { geometry in
            SubtitleCaption(cue: SubtitleStyleLabelsKt.subtitlePreviewCue, style: style)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                .padding(.bottom, Self.baseInset + geometry.size.height * CGFloat(style.position.lift))
        }
        .aspectRatio(Self.aspectRatio, contentMode: .fit)
        .background(LinearGradient(colors: [theme.colors.accent, theme.colors.muted], startPoint: .topLeading, endPoint: .bottomTrailing))
        .clipShape(.rect(cornerRadius: Radius.l))
        .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(theme.colors.line))
        .accessibilityHidden(true)
    }
}
