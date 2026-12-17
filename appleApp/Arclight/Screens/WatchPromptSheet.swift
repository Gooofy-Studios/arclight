import Shared
import SwiftUI

struct WatchPromptSheet: View {
    let prompt: WatchPrompt
    let onAnswer: (Bool) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xl) {
            VStack(alignment: .leading, spacing: Space.s) {
                Text(prompt.title).textStyle(.title)
                Text(prompt.message).textStyle(.body).foregroundStyle(theme.colors.muted)
            }
            VStack(spacing: Space.s) {
                Button(prompt.allLabel) { onAnswer(true) }.buttonStyle(ArclightButtonStyle())
                Button(prompt.oneLabel) { onAnswer(false) }.buttonStyle(ArclightButtonStyle(kind: .secondary))
            }
        }
        .fittedSheet()
    }
}
