struct MenuOption<Value: Hashable>: Equatable {
    let value: Value
    let label: String
    var isEnabled = true
}
