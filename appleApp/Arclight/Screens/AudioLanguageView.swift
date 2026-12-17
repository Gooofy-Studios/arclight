import Shared
import SwiftUI

struct PlaybackSettingsCard: View {
    var body: some View {
        WithViewModel(make: makePlaybackSettingsStore) { store in
            VStack(alignment: .leading, spacing: Space.xs) {
                FieldLabel(text: "Playback")
                ListCard {
                    NavigationLink(value: Route.audioLanguage) {
                        ListRow("Audio language", icon: .globe, value: store.state.label)
                    }
                    .buttonStyle(.plain)
                    ListDivider()
                    WatchedThresholdRow()
                    ListDivider()
                    DownloadsWholeVideoRow()
                    ListDivider()
                    WarnsAwayFromServerRow()
                    ListDivider()
                    PlaysTrailersInAppRow()
                    if DeviceCapabilities.current.convertsProfileSeven {
                        ListDivider()
                        PrefersHdr10Row()
                    }
                }
            }
        }
    }
}

struct AudioLanguageView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        WithViewModel(make: makePlaybackSettingsStore) { store in
            ScrollView {
                VStack(alignment: .leading, spacing: Space.xl) {
                    LargeTitle(text: "Audio language", onBack: { dismiss() }).padding(.horizontal, Space.xl - Space.l)
                    ListCard {
                        LanguageRow(title: store.state.deviceOptionLabel, isSelected: store.state.chosen == nil) {
                            select(nil, in: store)
                        }
                        ForEach(store.viewModel.languages, id: \.code) { language in
                            ListDivider()
                            LanguageRow(title: language.name, isSelected: store.state.chosen?.code == language.code) {
                                select(language, in: store)
                            }
                        }
                    }
                }
                .frame(maxWidth: settingsMaxWidth, alignment: .leading)
                .padding(.horizontal, Space.l)
            }
        }
        .denScreen()
    }

    private func select(_ language: AudioLanguage?, in store: PlaybackSettingsStore) {
        store.viewModel.onAction(action: PlaybackSettingsActionSelectAudioLanguage(language: language))
    }
}

private typealias PlaybackSettingsStore = ViewModelStore<PlaybackSettingsViewModel, AudioLanguageSetting>

private func makePlaybackSettingsStore() -> PlaybackSettingsStore {
    ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.audioLanguage)
}

private struct WatchedThresholdRow: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.watchedThreshold) }) { store in
            Menu {
                Picker("Mark as watched at", selection: Binding(get: { store.state.percent }, set: { select($0, in: store) })) {
                    ForEach(store.viewModel.watchedThresholds, id: \.percent) { threshold in
                        Text(threshold.label).tag(threshold.percent)
                    }
                }
            } label: {
                ListRow("Mark as watched at", icon: .checkCircle, value: store.state.label)
            }
            .buttonStyle(.plain)
        }
    }

    private func select(_ percent: Int32, in store: ViewModelStore<PlaybackSettingsViewModel, WatchedThreshold>) {
        guard let threshold = store.viewModel.watchedThresholds.first(where: { $0.percent == percent }) else { return }
        store.viewModel.onAction(action: PlaybackSettingsActionSelectWatchedThreshold(threshold: threshold))
    }
}

private struct PrefersHdr10Row: View {
    var body: some View {
        PlaybackToggleRow(
            title: "Prefer HDR10",
            detail: "Instead of converting Dolby Vision profile 7",
            state: \.prefersHdr10,
            action: { PlaybackSettingsActionSetPrefersHdr10(enabled: $0) }
        )
    }
}

private struct DownloadsWholeVideoRow: View {
    var body: some View {
        PlaybackToggleRow(
            title: "Download whole video",
            detail: "On your server's network only. Makes seeking instant and is deleted when you close the player.",
            state: \.downloadsWholeVideo,
            action: { PlaybackSettingsActionSetDownloadsWholeVideo(enabled: $0) }
        )
    }
}

private struct WarnsAwayFromServerRow: View {
    var body: some View {
        PlaybackToggleRow(
            title: "Warn when away from your server",
            detail: "Asks before a video plays over the internet.",
            state: \.warnsAwayFromServer,
            action: { PlaybackSettingsActionSetWarnsAwayFromServer(enabled: $0) }
        )
    }
}

private struct PlaysTrailersInAppRow: View {
    var body: some View {
        PlaybackToggleRow(
            title: "Play trailers in Arclight",
            detail: "Off opens YouTube trailers in YouTube.",
            state: \.playsTrailersInApp,
            action: { PlaybackSettingsActionSetPlaysTrailersInApp(enabled: $0) }
        )
    }
}

private struct PlaybackToggleRow: View {
    let title: String
    let detail: String
    let state: KeyPath<PlaybackSettingsViewModel, SkieSwiftStateFlow<KotlinBoolean>>
    let action: (Bool) -> PlaybackSettingsAction

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: state) }) { store in
            Toggle(isOn: Binding(
                get: { store.state.boolValue },
                set: { store.viewModel.onAction(action: action($0)) }
            )) {
                VStack(alignment: .leading, spacing: 1) {
                    Text(title).textStyle(.bodyStrong)
                    Text(detail).textStyle(.secondary).foregroundStyle(.secondary)
                }
            }
            .toggleStyle(ArclightToggleStyle())
            .padding(.horizontal, Space.l)
            .padding(.vertical, 14)
        }
    }
}

private struct LanguageRow: View {
    let title: String
    let isSelected: Bool
    let onSelect: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: onSelect) {
            ListRow(title: title, showsChevron: false, leading: { EmptyView() }, trailing: {
                if isSelected { IconImage(.check, size: 20).foregroundStyle(theme.colors.accent) }
            })
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

struct EpisodeSettingsCard: View {
    private static var skipControlWidth: CGFloat { 196 }
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.episodes) }) { store in
            VStack(alignment: .leading, spacing: Space.xs) {
                FieldLabel(text: "Episodes")
                ListCard {
                    skipRow("Skip intro", mode: store.state.introSkip, store: store) { PlaybackSettingsActionSelectIntroSkip(mode: $0) }
                    ListDivider()
                    skipRow("Skip credits", mode: store.state.creditsSkip, store: store) { PlaybackSettingsActionSelectCreditsSkip(mode: $0) }
                    ListDivider()
                    Toggle(isOn: Binding(
                        get: { store.state.playsNextEpisode },
                        set: { store.viewModel.onAction(action: PlaybackSettingsActionSetPlaysNextEpisode(enabled: $0)) }
                    )) {
                        VStack(alignment: .leading, spacing: 1) {
                            Text("Play next episode").textStyle(.bodyStrong)
                            Text("Asks if you're still watching after 3").textStyle(.secondary).foregroundStyle(.secondary)
                        }
                    }
                    .toggleStyle(ArclightToggleStyle())
                    .padding(.horizontal, Space.l)
                    .padding(.vertical, 14)
                }
            }
            .task {
                for await effect in store.viewModel.effects where effect is PlaybackSettingsEffectShowPaywall {
                    openPaywall()
                }
            }
        }
    }

    private func skipRow(
        _ title: String,
        mode: SkipMode,
        store: ViewModelStore<PlaybackSettingsViewModel, EpisodeSettings>,
        action: @escaping (SkipMode) -> PlaybackSettingsAction
    ) -> some View {
        ListRow(title: title, showsChevron: false, leading: { EmptyView() }) {
            SegmentedControl(
                options: store.viewModel.skipModes.map { (value: $0, label: $0.label) },
                selection: Binding(get: { mode }, set: { store.viewModel.onAction(action: action($0)) })
            )
            .frame(width: Self.skipControlWidth)
        }
    }
}
