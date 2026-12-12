import Shared
import SwiftUI

struct AudioTrackMenu: View {
    let tracks: [AudioTrack]
    let selectedIndex: Int?
    let onSelect: (Int) -> Void

    var body: some View {
        Menu {
            Picker("Audio", selection: selection) {
                ForEach(tracks, id: \.streamIndex) { track in
                    Text(track.isPlayable ? track.label : "\(track.label) (not supported)")
                        .tag(Optional(Int(track.streamIndex)))
                        .selectionDisabled(!track.isPlayable)
                }
            }
        } label: {
            Image(systemName: "waveform")
        }
    }

    private var selection: Binding<Int?> {
        Binding(get: { selectedIndex }, set: { $0.map(onSelect) })
    }
}
