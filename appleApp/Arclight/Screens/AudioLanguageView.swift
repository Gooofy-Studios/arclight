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
