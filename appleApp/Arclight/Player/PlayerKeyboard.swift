import Shared
import SwiftUI
import UIKit

extension View {
    func onPlayerShortcut(perform action: @escaping (PlayerShortcut) -> Void) -> some View {
        background { PlayerKeyboard(onShortcut: action).frame(width: 0, height: 0) }
    }
}

private struct PlayerKeyboard: UIViewRepresentable {
    let onShortcut: (PlayerShortcut) -> Void

    func makeUIView(context: Context) -> KeyCommandView {
        KeyCommandView()
    }

    func updateUIView(_ view: KeyCommandView, context: Context) {
        view.onShortcut = onShortcut
        view.takeKeyboard()
    }
}

private final class KeyCommandView: UIView {
    private static let commands = PlayerKeys.shared.all.map { command(for: $0) }

    var onShortcut: (PlayerShortcut) -> Void = { _ in }

    override var canBecomeFirstResponder: Bool { true }
    override var keyCommands: [UIKeyCommand]? { Self.commands }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        takeKeyboard()
    }

    func takeKeyboard() {
        guard window != nil, !isFirstResponder else { return }
        becomeFirstResponder()
    }

    @objc private func pressed(_ command: UIKeyCommand) {
        guard let key = command.propertyList as? String, let shortcut = PlayerKeys.shared.of(key: key)?.shortcut else { return }
        onShortcut(shortcut)
    }

    private static func command(for key: PlayerKey) -> UIKeyCommand {
        let command = UIKeyCommand(
            title: key.title ?? "",
            action: #selector(pressed),
            input: input(for: key.key),
            propertyList: key.key,
            attributes: key.title == nil ? .hidden : []
        )
        command.wantsPriorityOverSystemBehavior = true
        if #available(iOS 26, *) { command.repeatBehavior = key.repeats ? .repeatable : .nonRepeatable }
        return command
    }

    private static func input(for key: String) -> String {
        switch key {
        case PlayerKeys.shared.LEFT: UIKeyCommand.inputLeftArrow
        case PlayerKeys.shared.RIGHT: UIKeyCommand.inputRightArrow
        case PlayerKeys.shared.UP: UIKeyCommand.inputUpArrow
        case PlayerKeys.shared.DOWN: UIKeyCommand.inputDownArrow
        case PlayerKeys.shared.ESCAPE: UIKeyCommand.inputEscape
        default: key
        }
    }
}
