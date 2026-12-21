import Shared
import SwiftUI

private let themeDescriptions: [ThemeName: String] = [.charcoal: "Warm brown, brass", .storm: "Blue-grey, copper"]
private let modeOptions: [(value: Appearance, label: String)] = [(.dark, "Dark"), (.light, "Light"), (.system, "System")]

struct AppearanceView: View {
    let appearance: AppearanceStore

    private var settings: AppearanceSettings { appearance.state }

    var body: some View {
        SettingsPage(title: "Appearance") {
            VStack(alignment: .leading, spacing: Space.xs) {
                SettingsGroupHeader(text: "Theme")
                HStack(spacing: Space.s) {
                    ForEach(ThemeName.allCases, id: \.self) { theme in
                        ThemeCard(name: theme, isSelected: theme == settings.theme) {
                            send(AppearanceActionSelectTheme(theme: theme))
                        }
                    }
                }
                SettingsGroupFooter(text: "More themes are coming.")
            }
            SettingsGroup {
                ListRow(title: "Mode", showsChevron: false, leading: { EmptyView() }, trailing: {
                    SegmentedControl(
                        options: modeOptions,
                        selection: binding(\.appearance) { AppearanceActionSelectAppearance(appearance: $0) },
                        fillsWidth: false,
                        style: .compact
                    )
                })
                ListDivider()
                ToggleRow(
                    title: "Show media badges",
                    subtitle: "4K and Dolby Vision on posters",
                    isOn: binding(\.showsMediaBadges) { AppearanceActionShowMediaBadges(shows: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Blur backgrounds",
                    subtitle: "Softens the artwork behind movies and shows",
                    isOn: binding(\.blursBackdrops) { AppearanceActionBlurBackdrops(blurs: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Home carousel",
                    subtitle: "Featured picks at the top of Home",
                    isOn: binding(\.showsCarousel) { AppearanceActionShowCarousel(shows: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Tab switch glitch",
                    subtitle: "A quick flicker of static when you change tabs",
                    isOn: binding(\.glitchesTabSwitch) { AppearanceActionGlitchTabSwitch(glitches: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Zoom into titles",
                    subtitle: "A movie or show grows out of the poster you tap",
                    isOn: binding(\.zoomsIntoTitles) { AppearanceActionZoomIntoTitles(zooms: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Animated splash",
                    subtitle: "When off, Arclight opens on the still logo",
                    isOn: binding(\.showsSplash) { AppearanceActionShowSplash(shows: $0) }
                )
                if settings.showsSplash {
                    ListDivider()
                    ToggleRow(
                        title: "Splash sound",
                        subtitle: "Plays with the splash, unless your phone is on silent",
                        isOn: binding(\.playsSplashSound) { AppearanceActionPlaySplashSound(plays: $0) }
                    )
                }
            }
        }
    }

    private func send(_ action: AppearanceAction) {
        appearance.viewModel.onAction(action: action)
    }

    private func binding<Value>(_ value: KeyPath<AppearanceSettings, Value>, action: @escaping (Value) -> AppearanceAction) -> Binding<Value> {
        Binding(get: { settings[keyPath: value] }, set: { send(action($0)) })
    }
}

private struct ThemeCard: View {
    let name: ThemeName
    let isSelected: Bool
    let onSelect: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: onSelect) {
            VStack(alignment: .leading, spacing: 1) {
                ThemeSwatch(colors: .of(name, isDark: theme.isDark))
                HStack {
                    Text(name.name).textStyle(.bodyStrong)
                    Spacer()
                    if isSelected { IconImage(.checkCircle, size: 18).foregroundStyle(theme.colors.accent) }
                }
                .padding(.top, 10)
                .padding(.horizontal, Space.xxs)
                Text(themeDescriptions[name] ?? "")
                    .textStyle(.caption)
                    .fontWeight(.regular)
                    .foregroundStyle(theme.colors.muted)
                    .padding(.horizontal, Space.xxs)
            }
            .padding(10)
            .padding(.bottom, 2)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(theme.colors.surface, in: .rect(cornerRadius: Radius.l))
            .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(isSelected ? theme.colors.accent : theme.colors.line, lineWidth: isSelected ? 2 : 1))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct ThemeSwatch: View {
    let colors: ThemeColors

    var body: some View {
        GeometryReader { proxy in
            ZStack(alignment: .topLeading) {
                RoundedRectangle(cornerRadius: 4).fill(colors.raised).frame(width: proxy.size.width * 0.6, height: 8).offset(x: 10, y: 12)
                RoundedRectangle(cornerRadius: 4).fill(colors.raised.opacity(0.6)).frame(width: proxy.size.width * 0.4, height: 8).offset(x: 10, y: 28)
                Capsule().fill(colors.accent).frame(width: 60, height: 20).offset(x: 10, y: proxy.size.height - 30)
            }
        }
        .frame(height: 92)
        .background(colors.bg, in: .rect(cornerRadius: 15))
    }
}
