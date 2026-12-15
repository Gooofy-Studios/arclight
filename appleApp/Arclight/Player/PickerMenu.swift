import Shared
import SwiftUI

struct MenuOption<Value: Hashable>: Equatable {
    let value: Value
    let label: String
    var isEnabled = true
}

struct SyncControl: Equatable {
    let title: String
    let seconds: Double
    let onAdjust: (Int) -> Void
    let onReset: () -> Void

    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.title == rhs.title && lhs.seconds == rhs.seconds
    }
}

struct PickerMenu<Value: Hashable>: View, Equatable {
    let title: String
    let icon: ArclightIcon
    var isActive = false
    let options: [MenuOption<Value>]
    let selection: Value
    var sync: SyncControl?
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
            if let sync {
                SyncSection(sync: sync)
            }
        } label: {
            ChipLabel(icon: icon, label: title, isActive: isActive)
        }
    }

    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.isActive == rhs.isActive && lhs.options == rhs.options && lhs.selection == rhs.selection && lhs.sync == rhs.sync
    }
}

private struct SyncSection: View {
    let sync: SyncControl

    var body: some View {
        Section(sync.title) {
            ControlGroup {
                Button("Earlier") { sync.onAdjust(-1) }
                Button("Sync \(SyncOffsets.companion.label(seconds: sync.seconds))", action: sync.onReset)
                Button("Later") { sync.onAdjust(1) }
            }
            .menuActionDismissBehavior(.disabled)
        }
    }
}
