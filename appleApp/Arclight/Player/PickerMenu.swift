import SwiftUI

struct MenuOption<Value: Hashable>: Equatable {
    let value: Value
    let label: String
    var isEnabled = true
}

struct PickerMenu<Value: Hashable>: View, Equatable {
    let title: String
    let icon: ArclightIcon
    var isActive = false
    let options: [MenuOption<Value>]
    let selection: Value
    let onSelect: (Value) -> Void
    let onOpenChange: (Bool) -> Void

    var body: some View {
        Menu {
            Picker(title, selection: Binding(get: { selection }, set: onSelect)) {
                ForEach(options, id: \.value) { option in
                    Text(option.label)
                        .tag(option.value)
                        .selectionDisabled(!option.isEnabled)
                }
            }
            .onAppear { onOpenChange(true) }
            .onDisappear { onOpenChange(false) }
        } label: {
            ChipLabel(icon: icon, label: title, isActive: isActive)
        }
    }

    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.isActive == rhs.isActive && lhs.options == rhs.options && lhs.selection == rhs.selection
    }
}
