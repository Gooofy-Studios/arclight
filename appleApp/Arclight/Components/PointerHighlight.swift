import SwiftUI

extension View {
    func pointerHighlight(_ shape: some Shape = Capsule(), isEnabled: Bool = true) -> some View {
        contentShape(.hoverEffect, shape).hoverEffect(.highlight, isEnabled: isEnabled)
    }
}
