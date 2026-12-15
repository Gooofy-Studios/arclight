import ArclightPlayer
import Shared
import SwiftUI

struct SubtitleOverlay<Engine: PlaybackEngine>: View {
    private static var refreshInterval: TimeInterval { 0.1 }

    let subtitles: SubtitleState
    let style: SubtitleStyle
    let sync: SyncOffsets
    let engine: Engine
    let topInset: CGFloat
    let bottomInset: CGFloat

    var body: some View {
        GeometryReader { geometry in
            TimelineView(.periodic(from: .now, by: Self.refreshInterval)) { _ in
                let cues = subtitles.cuesAt(seconds: sync.subtitleTime(playbackSeconds: engine.playbackTime))
                ZStack {
                    CaptionStack(cues: cues, style: style, row: .top, alignment: .top)
                    CaptionStack(cues: cues, style: style, row: .middle, alignment: .center)
                    CaptionStack(cues: cues, style: style, row: .bottom, alignment: .bottom)
                }
                .padding(.horizontal)
                .padding(.top, topInset)
                .padding(.bottom, bottomInset + geometry.size.height * CGFloat(style.position.lift))
            }
        }
        .allowsHitTesting(false)
    }
}

private struct CaptionStack: View {
    let cues: [SubtitleCue]
    let style: SubtitleStyle
    let row: SubtitleRow
    let alignment: Alignment

    var body: some View {
        VStack(spacing: Space.xxs) {
            ForEach(Array(cues.filter { $0.placement.row == row }.enumerated()), id: \.offset) { _, cue in
                SubtitleCaption(cue: cue, style: style).frame(maxWidth: .infinity, alignment: cue.placement.column.alignment)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: alignment)
    }
}

struct SubtitleCaption: View {
    let cue: SubtitleCue
    let style: SubtitleStyle
    @ScaledMetric(relativeTo: .title3) private var baseSize: CGFloat = 20

    var body: some View {
        cue.spans.reduce(Text(verbatim: "")) { $0 + styled($1) }
            .font(.system(size: baseSize * CGFloat(cue.sizeScale * style.size.scale), weight: .semibold))
            .multilineTextAlignment(cue.placement.column.textAlignment)
            .foregroundStyle(Color(rgb: Int(style.color.rgb)))
            .modifier(CaptionBackground(background: style.background))
    }

    private func styled(_ span: SubtitleSpan) -> Text {
        var text = Text(verbatim: span.text)
        if span.isItalic { text = text.italic() }
        if span.isBold { text = text.bold() }
        if span.isUnderline { text = text.underline() }
        if let rgb = span.rgb?.intValue { text = text.foregroundStyle(Color(rgb: rgb)) }
        return text
    }
}

private struct CaptionBackground: ViewModifier {
    private static var boxOpacity: Double { 0.5 }
    private static var outlineWidth: CGFloat { 1.2 }

    let background: SubtitleBackground

    func body(content: Content) -> some View {
        switch background {
        case .none:
            content.shadow(color: .black, radius: 2)
        case .outline:
            content
                .shadow(color: .black, radius: 0, x: Self.outlineWidth, y: Self.outlineWidth)
                .shadow(color: .black, radius: 0, x: -Self.outlineWidth, y: -Self.outlineWidth)
                .shadow(color: .black, radius: 0, x: Self.outlineWidth, y: -Self.outlineWidth)
                .shadow(color: .black, radius: 0, x: -Self.outlineWidth, y: Self.outlineWidth)
        case .box:
            content
                .shadow(color: .black, radius: 2)
                .padding(.horizontal, 8)
                .padding(.vertical, 4)
                .background(.black.opacity(Self.boxOpacity), in: .rect(cornerRadius: 6))
        }
    }
}

private extension SubtitleColumn {
    var alignment: Alignment {
        switch self {
        case .left: .leading
        case .center: .center
        case .right: .trailing
        }
    }

    var textAlignment: TextAlignment {
        switch self {
        case .left: .leading
        case .center: .center
        case .right: .trailing
        }
    }
}

private extension Color {
    init(rgb: Int) {
        self.init(red: Double(rgb >> 16 & 0xFF) / 255, green: Double(rgb >> 8 & 0xFF) / 255, blue: Double(rgb & 0xFF) / 255)
    }
}
