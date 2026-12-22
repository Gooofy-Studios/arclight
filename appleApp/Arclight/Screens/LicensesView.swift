import Shared
import SwiftUI

struct LicensesView: View {
    private let libraries = OpenSourceLibraries.shared.on(platform: .apple)

    var body: some View {
        SettingsPage(title: AboutCopy.shared.LICENSES) {
            SettingsGroup {
                ForEach(Array(libraries.enumerated()), id: \.offset) { index, library in
                    if index > 0 { ListDivider() }
                    NavigationRow(route: .license(name: library.name), title: library.name, subtitle: library.license.title)
                }
            }
        }
    }
}

struct LicenseView: View {
    let library: OpenSourceLibrary
    @Environment(\.theme) private var theme

    private var text: String {
        guard let url = Bundle.main.url(forResource: library.license.file, withExtension: "txt") else { return "" }
        return (try? String(contentsOf: url, encoding: .utf8)) ?? ""
    }

    var body: some View {
        SettingsPage(title: library.name) {
            Text(library.fullText(licenseText: text))
                .textStyle(.secondary)
                .foregroundStyle(theme.colors.muted)
                .textSelection(.enabled)
                .padding(.horizontal, Space.xxs)
            Link(AboutCopy.shared.SOURCE_CODE, destination: URL(string: library.source)!)
                .textStyle(.bodyStrong)
                .foregroundStyle(theme.colors.accent)
                .padding(.horizontal, Space.xxs)
        }
    }
}
