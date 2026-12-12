import Shared
import SwiftUI

struct SubtitleMenu: View {
    let tracks: [SubtitleTrack]
    let selectedIndex: Int?
    let onSelect: (Int?) -> Void
    let onOpenChange: (Bool) -> Void

    var body: some View {
        Menu {
            Picker("Subtitles", selection: selection) {
                Text("Off").tag(Int?.none)
                ForEach(tracks, id: \.streamIndex) { track in
                    Text(track.label).tag(Optional(Int(track.streamIndex)))
                }
            }
            .onAppear { onOpenChange(true) }
            .onDisappear { onOpenChange(false) }
        } label: {
            Image(systemName: selectedIndex == nil ? "captions.bubble" : "captions.bubble.fill")
        }
    }

    private var selection: Binding<Int?> {
        Binding(get: { selectedIndex }, set: onSelect)
    }
}

extension SubtitleMenu: Equatable {
    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.tracks == rhs.tracks && lhs.selectedIndex == rhs.selectedIndex
    }
}
