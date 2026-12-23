import ArclightPlayer
import Shared
import SwiftUI

enum PlayerPanelKind: Hashable {
    case audio, subtitles, subtitleStyle, speed, settings, quality, version, info, cast
}

struct PlayerPanelView<Engine: PlaybackEngine>: View {
    let kind: PlayerPanelKind
    @ObservedObject var engine: Engine
    let context: PlayerContext
    let isSheet: Bool
    @Binding var speed: Double
    let onOpen: (PlayerPanelKind?) -> Void

    var body: some View {
        switch kind {
        case .audio: audio
        case .subtitles: subtitles
        case .subtitleStyle: SubtitleStylePanel(context: context, isSheet: isSheet, onClose: close)
        case .speed: speedOptions
        case .settings: PlayerSettingsPanel(context: context, canBoostVolume: engine.supportsVolumeBoost, isSheet: isSheet, onOpen: onOpen)
        case .quality: quality
        case .version: version
        case .info: PlaybackInfoCard(rows: engine.diagnosticRows, context: context, onClose: close)
        case .cast: CastPanel(context: context, isSheet: isSheet, onClose: close)
        }
    }

    private var audio: some View {
        PlayerPanel(title: "Audio", isSheet: isSheet, onClose: close) {
            ForEach(context.plan.audioTracks, id: \.streamIndex) { track in
                let isEnabled = track.isPlayable || context.stream.isTranscoded
                PanelOptionRow(
                    title: isEnabled ? track.label : "\(track.label) (not supported)",
                    isSelected: Int(track.streamIndex) == context.stream.audioStreamIndex?.intValue,
                    isEnabled: isEnabled
                ) { context.actions.selectAudio(Int(track.streamIndex)) }
            }
        } footer: {
            if engine.supportsAudioOffset {
                PanelSyncFooter(sync: context.syncControl(.audio, title: "Audio delay"))
            }
        }
    }

    private var subtitles: some View {
        PlayerPanel(title: "Subtitles", isSheet: isSheet, onClose: close) {
            PanelOptionRow(title: "Off", isSelected: context.subtitles.streamIndex == nil) { context.actions.selectSubtitle(nil) }
            ForEach(context.plan.subtitleTracks, id: \.streamIndex) { track in
                PanelOptionRow(title: track.label, isSelected: Int(track.streamIndex) == context.subtitles.streamIndex?.intValue) {
                    context.actions.selectSubtitle(Int(track.streamIndex))
                }
            }
        } footer: {
            if context.device == nil {
                PanelFooterDivider()
                PanelNavigationRow(title: "Style", value: context.subtitleStyle.summary) { onOpen(.subtitleStyle) }
                PanelSyncFooter(sync: context.syncControl(.subtitles, title: "Subtitle delay"))
            }
        }
    }

    private var speedOptions: some View {
        PlayerPanel(title: "Speed", isSheet: isSheet, onClose: close) {
            ForEach(PlaybackSpeed.shared.options.map(\.doubleValue), id: \.self) { option in
                PanelOptionRow(title: PlaybackSpeed.shared.label(speed: option), isSelected: option == speed) {
                    speed = option
                    close()
                }
            }
        }
    }

    private var quality: some View {
        PlayerPanel(title: "Quality", isSheet: isSheet, onClose: close) {
            ForEach(context.plan.qualities, id: \.self) { option in
                PanelOptionRow(title: option.label, tag: option.isOriginal ? "Direct play" : nil, isSelected: option == context.stream.quality) {
                    context.actions.selectQuality(option)
                    close()
                }
            }
        } footer: {
            QualityNote()
        }
    }

    private var version: some View {
        PlayerPanel(title: "Version", isSheet: isSheet, onClose: close) {
            ForEach(context.plan.versions, id: \.self) { option in
                PanelOptionRow(title: option.label, subtitle: option.detail.isEmpty ? nil : option.detail, tag: option.isBest ? "Best here" : nil, isSelected: option == context.plan.selectedVersion) {
                    context.actions.selectVersion(option)
                    close()
                }
            }
        }
    }

    private func close() {
        onOpen(nil)
    }
}

private struct QualityNote: View {
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            PanelFooterDivider()
            Text("Original plays the file as is. Lower options save data but ask your server to convert the video.")
                .textStyle(.secondary)
                .foregroundStyle(theme.colors.muted)
                .padding(.horizontal, PlayerPanelLayout.rowInset)
                .padding(.vertical, Space.s)
        }
    }
}

private struct PlayerSettingsPanel: View {
    let context: PlayerContext
    let canBoostVolume: Bool
    let isSheet: Bool
    let onOpen: (PlayerPanelKind?) -> Void

    var body: some View {
        PlayerPanel(title: "Settings", isSheet: isSheet, onClose: { onOpen(nil) }) {
            ForEach(PlayerControlSection.allCases, id: \.self) { section in
                PanelSectionHeader(title: section.title)
                if section == .playback { videoRows }
                PlayerControlRows(controls: context.controls, section: section, canBoostVolume: canBoostVolume, onUpdate: context.actions.updateControls) { row in
                    switch row {
                    case .toggle(let title, let subtitle, let isOn): PanelToggleRow(title: title, isOn: isOn, subtitle: subtitle)
                    case .choice(let title, let subtitle, let options, let selection): PanelChoiceRow(title: title, subtitle: subtitle, options: options, selection: selection)
                    }
                }
            }
        }
    }

    @ViewBuilder private var videoRows: some View {
        if context.plan.qualities.count > 1 {
            PanelNavigationRow(title: "Quality", value: context.stream.quality.label) { onOpen(.quality) }
        }
        if context.plan.versions.count > 1 {
            PanelNavigationRow(title: "Version", value: context.plan.selectedVersion.label) { onOpen(.version) }
        }
        PanelNavigationRow(title: "Playback info", value: context.stream.isTranscoded ? "Converted" : "Direct play") { onOpen(.info) }
    }
}

private struct InfoRow: View {
    let label: String
    let value: String
    @Environment(\.theme) private var theme

    var body: some View {
        GridRow {
            Text(label).textStyle(.secondary).foregroundStyle(theme.colors.muted)
            Text(value).textStyle(.secondary).fontWeight(.semibold).monospacedDigit()
        }
    }
}

struct PlaybackInfoCard: View {
    private static var width: CGFloat { 470 }

    let rows: [PlaybackDiagnostics.Row]
    let context: PlayerContext
    let onClose: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            HStack {
                Text("Playback info").textStyle(.section)
                PanelTag(text: context.stream.isTranscoded ? "Converted" : "Direct play")
                Spacer()
                Button(action: onClose) { IconImage(.x, size: 20).opacity(0.7).frame(width: 36, height: 36) }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Close")
            }
            ScrollView {
                VStack(alignment: .leading, spacing: Space.s) {
                    Grid(alignment: .leadingFirstTextBaseline, horizontalSpacing: Space.s, verticalSpacing: 6) {
                        InfoRow(label: "Network", value: context.networkLabel)
                        ForEach(rows) { InfoRow(label: $0.label, value: $0.value) }
                    }
                    Text(playbackExplanation(plan: context.plan, stream: context.stream).text)
                        .textStyle(.secondary)
                        .padding(Space.s)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(theme.colors.accent.opacity(0.12), in: .rect(cornerRadius: 16))
                }
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .foregroundStyle(theme.colors.text)
        .textSelection(.enabled)
        .padding(.horizontal, Space.xl)
        .padding(.vertical, Space.l)
        .frame(maxWidth: Self.width)
        .panelSurface()
        .padding(PlayerPanelLayout.inset)
    }
}
