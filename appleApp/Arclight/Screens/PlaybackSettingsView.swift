import Shared
import SwiftUI

struct PlaybackSettingsView: View {
    var body: some View {
        WithViewModel(make: makePlaybackSettingsStore) { store in
            SettingsPage(title: "Playback") {
                SettingsGroup(header: "Language") {
                    NavigationRow(route: .audioLanguage, title: "Audio", value: store.state.label)
                    ListDivider()
                    SubtitleLanguageRow()
                }
                SettingsGroup {
                    NavigationRow(route: .playerSettings, title: "Video player", subtitle: "Standby, screen, buttons and gestures")
                }
                if DeviceCapabilities.current.convertsProfileSeven {
                    SettingsGroup(header: "Picture") {
                        PrefersHdr10Row()
                    }
                }
                EpisodeSettingsGroup()
                SettingsGroup {
                    WatchedThresholdRow()
                }
                SettingsGroup {
                    BufferSizeRow()
                    ListDivider()
                    WarnsAwayFromServerRow()
                    ListDivider()
                    PlaysTrailersInAppRow()
                }
            }
        }
    }
}

struct AudioLanguageView: View {
    var body: some View {
        WithViewModel(make: makePlaybackSettingsStore) { store in
            SettingsPage(title: "Audio language") {
                SettingsGroup {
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
        }
    }

    private func select(_ language: AudioLanguage?, in store: PlaybackSettingsStore) {
        store.viewModel.onAction(action: PlaybackSettingsActionSelectAudioLanguage(language: language))
    }
}

struct SubtitleLanguageRow: View {
    var body: some View {
        WithViewModel(make: makeSubtitleLanguageStore) { store in
            NavigationRow(route: .subtitleLanguage, title: "Subtitle language", value: store.state.label)
        }
    }
}

struct SubtitleLanguageView: View {
    var body: some View {
        WithViewModel(make: makeSubtitleLanguageStore) { store in
            SettingsPage(title: "Subtitle language") {
                if store.state.language != nil {
                    SettingsGroup {
                        ListRow(title: "Show", subtitle: store.state.timingDetail, showsChevron: false, leading: { EmptyView() }) {
                            SegmentedControl(
                                options: store.viewModel.subtitleTimings.map { (value: $0, label: $0.label) },
                                selection: Binding(get: { store.state.timing }, set: { select(SubtitleLanguageSetting(language: store.state.language, timing: $0), in: store) }),
                                fillsWidth: false,
                                style: .compact
                            )
                        }
                    }
                }
                SettingsGroup(footer: PlaybackSettingsViewModelKt.SUBTITLE_LANGUAGE_NOTE) {
                    LanguageRow(title: PlaybackSettingsViewModelKt.SUBTITLES_OFF_LABEL, isSelected: store.state.language == nil) {
                        select(SubtitleLanguageSetting(language: nil, timing: store.state.timing), in: store)
                    }
                    ForEach(store.viewModel.languages, id: \.code) { language in
                        ListDivider()
                        LanguageRow(title: language.name, isSelected: store.state.language?.code == language.code) {
                            select(SubtitleLanguageSetting(language: language, timing: store.state.timing), in: store)
                        }
                    }
                }
            }
        }
    }

    private func select(_ setting: SubtitleLanguageSetting, in store: SubtitleLanguageStore) {
        store.viewModel.onAction(action: PlaybackSettingsActionSelectSubtitleLanguage(setting: setting))
    }
}

private typealias SubtitleLanguageStore = ViewModelStore<PlaybackSettingsViewModel, SubtitleLanguageSetting>

private func makeSubtitleLanguageStore() -> SubtitleLanguageStore {
    ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.subtitleLanguage)
}

private typealias PlaybackSettingsStore = ViewModelStore<PlaybackSettingsViewModel, AudioLanguageSetting>

private func makePlaybackSettingsStore() -> PlaybackSettingsStore {
    ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.audioLanguage)
}

private struct WatchedThresholdRow: View {
    @State private var isPicking = false

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.watchedThreshold) }) { store in
            Button { isPicking = true } label: {
                ListRow(title: "Mark as watched at", value: store.state.label, leading: { EmptyView() }, trailing: { EmptyView() })
            }
            .buttonStyle(.plain)
            .bottomSheet(isPresented: $isPicking) {
                let thresholds = store.viewModel.watchedThresholds
                PickerSheet(
                    title: "Mark as watched at",
                    options: thresholds.map { PickerOption(title: $0.label, isSelected: $0.percent == store.state.percent) }
                ) { index in
                    store.viewModel.onAction(action: PlaybackSettingsActionSelectWatchedThreshold(threshold: thresholds[index]))
                    isPicking = false
                }
            }
        }
    }
}

private struct PrefersHdr10Row: View {
    var body: some View {
        PlaybackToggleRow(
            title: "Prefer HDR10 for converted Dolby Vision",
            detail: "Some profile 7 files look better this way",
            state: \.prefersHdr10,
            action: { PlaybackSettingsActionSetPrefersHdr10(enabled: $0) }
        )
    }
}

private struct BufferSizeRow: View {
    @State private var isPicking = false

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.bufferSize) }) { store in
            Button { isPicking = true } label: {
                ListRow(title: "Buffer", subtitle: "How much of a video loads ahead", value: store.state.label, leading: { EmptyView() }, trailing: { EmptyView() })
            }
            .buttonStyle(.plain)
            .bottomSheet(isPresented: $isPicking) {
                let sizes = store.viewModel.bufferSizes
                PickerSheet(
                    title: "Buffer",
                    options: sizes.map { PickerOption(title: $0.label, isSelected: $0 == store.state) }
                ) { index in
                    store.viewModel.onAction(action: PlaybackSettingsActionSelectBufferSize(size: sizes[index]))
                    isPicking = false
                }
            }
        }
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
            detail: "When off, trailers open in the YouTube app or your browser.",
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
            ToggleRow(title: title, subtitle: detail, isOn: Binding(
                get: { store.state.boolValue },
                set: { store.viewModel.onAction(action: action($0)) }
            ))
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

private struct EpisodeSettingsGroup: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.episodes) }) { store in
            SettingsGroup(header: "Episodes") {
                skipRow("Skip intro", mode: store.state.introSkip, store: store) { PlaybackSettingsActionSelectIntroSkip(mode: $0) }
                ListDivider()
                skipRow("Skip credits", mode: store.state.creditsSkip, store: store) { PlaybackSettingsActionSelectCreditsSkip(mode: $0) }
                ListDivider()
                ToggleRow(title: "Play next episode", subtitle: "Asks if you're still watching after 3", isOn: Binding(
                    get: { store.state.playsNextEpisode },
                    set: { store.viewModel.onAction(action: PlaybackSettingsActionSetPlaysNextEpisode(enabled: $0)) }
                ))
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
                selection: Binding(get: { mode }, set: { store.viewModel.onAction(action: action($0)) }),
                fillsWidth: false,
                style: .compact
            )
        }
    }
}
