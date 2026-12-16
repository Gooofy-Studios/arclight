import Shared
import SwiftUI

struct FilterMenu: View {
    let chip: FilterChip
    let onSelect: (KotlinInt?) -> Void

    var body: some View {
        Menu {
            CheckedMenuButton(title: "Any", isSelected: !chip.isActive) { onSelect(nil) }
            ForEach(Array(chip.options.enumerated()), id: \.offset) { index, label in
                CheckedMenuButton(title: label, isSelected: chip.selectedIndex?.intValue == index) { onSelect(KotlinInt(value: Int32(index))) }
            }
        } label: {
            FilterChipLabel(text: chip.label, isSelected: chip.isActive, showsChevron: true)
        }
    }
}

struct CheckedMenuButton: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            if isSelected {
                Label(title, systemImage: "checkmark")
            } else {
                Text(title)
            }
        }
    }
}
