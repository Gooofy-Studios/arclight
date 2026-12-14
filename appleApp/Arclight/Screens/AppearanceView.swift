import Shared
import SwiftUI

private let themeDescriptions: [ThemeName: String] = [.charcoal: "Warm brown, brass", .storm: "Blue-grey, copper"]
private let modeOptions: [(value: Appearance, label: String)] = [(.dark, "Dark"), (.light, "Light"), (.system, "System")]

struct AppearanceView: View {
    let appearance: AppearanceStore
    @Environment(\.dismiss) private var dismiss

    private var settings: AppearanceSettings { appearance.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                LargeTitle(text: "Appearance", onBack: { dismiss() }).padding(.horizontal, Space.xl - Space.l)
                VStack(alignment: .leading, spacing: Space.xs) {
                    FieldLabel(text: "Theme")
                    HStack(spacing: Space.s) {
                        ForEach(ThemeName.allCases, id: \.self) { theme in
                            ThemeCard(name: theme, isSelected: theme == settings.theme) {
                                send(AppearanceActionSelectTheme(theme: theme))
                            }
                        }
                    }
                }
                ListCard {
                    ListRow(title: "Mode", showsChevron: false, leading: { EmptyView() }, trailing: {
                        SegmentedControl(options: modeOptions, selection: binding(\.appearance) { AppearanceActionSelectAppearance(appearance: $0) })
                            .frame(width: 220)
                    })
                    ListDivider()
                    Toggle(isOn: binding(\.showsMediaBadges) { AppearanceActionShowMediaBadges(shows: $0) }) {
                        VStack(alignment: .leading, spacing: 1) {
                            Text("Show media badges").textStyle(.bodyStrong)
                            Text("4K and Dolby Vision on posters").textStyle(.secondary).foregroundStyle(.secondary)
                        }
                    }
                    .toggleStyle(ArclightToggleStyle())
                    .padding(.horizontal, Space.l)
                    .padding(.vertical, 14)
                }
            }
            .frame(maxWidth: settingsMaxWidth, alignment: .leading)
            .padding(.horizontal, Space.l)
        }
        .denScreen()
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
            VStack(alignment: .leading, spacing: Space.xxs) {
                ThemeSwatch(colors: .of(name, isDark: theme.isDark))
                HStack {
                    Text(name.name).textStyle(.bodyStrong)
                    Spacer()
                    if isSelected { IconImage(.checkCircle, size: 20).foregroundStyle(theme.colors.accent) }
                }
                .padding(.top, Space.s)
                Text(themeDescriptions[name] ?? "").textStyle(.secondary).foregroundStyle(theme.colors.muted)
            }
            .padding(Space.m)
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
        VStack(alignment: .leading, spacing: 5) {
            RoundedRectangle(cornerRadius: 4).fill(colors.raised).frame(height: 7)
            RoundedRectangle(cornerRadius: 4).fill(colors.raised).frame(width: 18, height: 7)
            Spacer()
            RoundedRectangle(cornerRadius: 6).fill(colors.accent).frame(height: 20)
        }
        .padding(6)
        .frame(width: 44, height: 88)
        .background(colors.bg, in: .rect(cornerRadius: Space.s))
    }
}
