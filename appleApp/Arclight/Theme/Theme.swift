import Shared
import SwiftUI

struct Theme: Equatable {
    let name: ThemeName
    let isDark: Bool

    var colors: ThemeColors { .of(name, isDark: isDark) }
    var inverted: ThemeColors { .of(name, isDark: !isDark) }
}

extension EnvironmentValues {
    @Entry var theme = Theme(name: .charcoal, isDark: true)
}

extension ThemeColors {
    static func of(_ name: ThemeName, isDark: Bool) -> ThemeColors {
        switch name {
        case .charcoal: isDark ? .charcoalDark : .charcoalLight
        case .storm: isDark ? .stormDark : .stormLight
        }
    }
}

struct ThemedRoot<Content: View>: View {
    let settings: AppearanceSettings
    @ViewBuilder let content: () -> Content
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let theme = Theme(name: settings.theme, isDark: colorScheme == .dark)
        content()
            .environment(\.theme, theme)
            .foregroundStyle(theme.colors.text)
            .tint(theme.colors.accent)
            .preferredColorScheme(settings.appearance.colorScheme)
    }
}

struct DarkThemed<Content: View>: View {
    @ViewBuilder let content: () -> Content
    @Environment(\.theme) private var theme

    var body: some View {
        content()
            .environment(\.theme, Theme(name: theme.name, isDark: true))
            .environment(\.colorScheme, .dark)
    }
}

private extension Appearance {
    var colorScheme: ColorScheme? {
        switch self {
        case .system: nil
        case .dark: .dark
        case .light: .light
        }
    }
}
