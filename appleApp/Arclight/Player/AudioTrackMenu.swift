import Shared
import SwiftUI

struct AudioTrackMenu: View {
    let tracks: [AudioTrack]
    let selectedIndex: Int?
    let onSelect: (Int) -> Void
    let onOpenChange: (Bool) -> Void

    var body: some View {
        Menu {
            Picker("Audio", selection: selection) {
                ForEach(tracks, id: \.streamIndex) { track in
                    Text(track.isPlayable ? track.label : "\(track.label) (not supported)")
                        .tag(Optional(Int(track.streamIndex)))
                        .selectionDisabled(!track.isPlayable)
                }
            }
            .onAppear { onOpenChange(true) }
            .onDisappear { onOpenChange(false) }
        } label: {
            Image(systemName: "waveform")
        }
    }

    private var selection: Binding<Int?> {
        Binding(get: { selectedIndex }, set: { $0.map(onSelect) })
    }
}

extension AudioTrackMenu: Equatable {
    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.tracks == rhs.tracks && lhs.selectedIndex == rhs.selectedIndex
    }
}
