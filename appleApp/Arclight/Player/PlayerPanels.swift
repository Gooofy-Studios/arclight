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
            PanelSectionHeader(title: "Playback")
            if context.plan.qualities.count > 1 {
                PanelNavigationRow(title: "Quality", value: context.stream.quality.label) { onOpen(.quality) }
            }
            if context.plan.versions.count > 1 {
                PanelNavigationRow(title: "Version", value: context.plan.selectedVersion.label) { onOpen(.version) }
            }
            PanelNavigationRow(title: "Playback info", value: context.stream.isTranscoded ? "Converted" : "Direct play") { onOpen(.info) }
            PanelToggleRow(
                title: "Volume boost",
                isOn: binding(\.boostsVolume) { $0.with(boostsVolume: $1) },
                subtitle: canBoostVolume ? "Swipe up past 100% for up to 200%" : "Not available with Converted playback"
            )
            PanelSectionHeader(title: "Buttons")
            PanelToggleRow(title: "Previous and next", isOn: binding(\.showsEpisodeButtons) { $0.with(showsEpisodeButtons: $1) })
            PanelToggleRow(title: "Skip buttons", isOn: binding(\.showsSkipButtons) { $0.with(showsSkipButtons: $1) })
            PanelChoiceRow(
                title: "Skip length",
                options: PlayerControlSettings.companion.SKIP_OPTIONS.map { (value: $0.int32Value, label: "\($0)s") },
                selection: binding(\.skipSeconds) { $0.with(skipSeconds: $1) }
            )
            PanelToggleRow(title: "Download speed", isOn: binding(\.showsDownloadSpeed) { $0.with(showsDownloadSpeed: $1) })
            PanelSectionHeader(title: "Gestures")
            PanelToggleRow(title: "Double tap to skip", isOn: binding(\.doubleTapSkips) { $0.with(doubleTapSkips: $1) })
            PanelToggleRow(title: "Swipe for volume and brightness", isOn: binding(\.swipeAdjusts) { $0.with(swipeAdjusts: $1) })
            PanelToggleRow(title: "Swipe sideways to seek", isOn: binding(\.swipeSeeks) { $0.with(swipeSeeks: $1) })
            PanelToggleRow(title: "Auto-rotate", isOn: binding(\.autoRotates) { $0.with(autoRotates: $1) })
            PanelChoiceRow(
                title: "Hold to speed up",
                options: HoldSpeed.allCases.map { (value: $0, label: $0.label) },
                selection: binding(\.holdSpeed) { $0.with(holdSpeed: $1) }
            )
        }
    }

    private func binding<Value>(
        _ keyPath: KeyPath<PlayerControlSettings, Value>,
        update: @escaping (PlayerControlSettings, Value) -> PlayerControlSettings
    ) -> Binding<Value> {
        Binding(
            get: { context.controls[keyPath: keyPath] },
            set: { context.actions.updateControls(update(context.controls, $0)) }
        )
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
