import Shared
import SwiftUI

enum PlayerControlRowContent {
    case toggle(title: String, subtitle: String?, isOn: Binding<Bool>)
    case choice(title: String, subtitle: String?, options: [(value: String, label: String)], selection: Binding<String>)
}

struct PlayerControlRows<Row: View>: View {
    let controls: PlayerControlSettings
    let section: PlayerControlSection
    let canBoostVolume: Bool
    var showsDividers = false
    let onUpdate: (PlayerControlSettings) -> Void
    @ViewBuilder let row: (PlayerControlRowContent) -> Row

    var body: some View {
        let rows = controls.rows(section: section, canBoostVolume: canBoostVolume)
        ForEach(rows, id: \.title) { item in
            if showsDividers, item.title != rows.first?.title { ListDivider() }
            row(content(of: item))
        }
    }

    private func content(of row: PlayerControlRow) -> PlayerControlRowContent {
        switch onEnum(of: row) {
        case .toggle(let toggle):
            .toggle(title: toggle.title, subtitle: toggle.subtitle, isOn: Binding(get: { toggle.isOn }, set: { _ in onUpdate(toggle.toggled) }))
        case .choice(let choice):
            .choice(title: choice.title, subtitle: choice.subtitle, options: choice.options.map { (value: $0.label, label: $0.label) }, selection: selection(of: choice))
        }
    }

    private func selection(of choice: PlayerControlRowChoice) -> Binding<String> {
        Binding(
            get: { choice.selected.label },
            set: { label in choice.options.first { $0.label == label }.map { onUpdate($0.chosen) } }
        )
    }
}
