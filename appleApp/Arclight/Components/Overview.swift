import SwiftUI

struct Overview: View {
    let text: String
    @State private var isExpanded = false

    var body: some View {
        Text(text)
            .textStyle(.body)
            .lineLimit(isExpanded ? nil : 5)
            .contentShape(.rect)
            .onTapGesture { withAnimation(.snappy) { isExpanded.toggle() } }
            .accessibilityAddTraits(.isButton)
    }
}
