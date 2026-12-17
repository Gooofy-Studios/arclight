import Shared
import SwiftUI

struct CastPanel: View {
    let context: PlayerContext
    let isSheet: Bool
    let onClose: () -> Void
    @StateObject private var airPlay = AirPlayPicker()
    @Environment(\.theme) private var theme

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.castDevicesViewModel(), state: \.state) }) { store in
            PlayerPanel(title: "Cast", isSheet: isSheet, onClose: onClose) {
                PanelSectionHeader(title: "Arclight on this Wi-Fi")
                if store.state.devices.isEmpty {
                    emptyNote
                }
                ForEach(store.state.devices, id: \.id) { device in
                    PanelOptionRow(title: device.name, isSelected: isPlaying(on: device)) { choose(device) }
                }
                if context.device == nil {
                    PanelSectionHeader(title: "Other devices")
                    PanelNavigationRow(title: "AirPlay", value: context.castingTo, action: airPlay.present)
                        .background(AirPlayPickerHost(picker: airPlay))
                } else {
                    PanelOptionRow(title: "Stop casting", isSelected: false) {
                        context.actions.castToDevice(nil)
                        onClose()
                    }
                }
            }
        }
    }

    private var emptyNote: some View {
        Text("Open Arclight on another phone or tablet on this Wi-Fi to cast with subtitles.")
            .textStyle(.secondary)
            .foregroundStyle(theme.colors.muted)
            .padding(.horizontal, PlayerPanelLayout.rowInset)
            .padding(.vertical, Space.xs)
    }

    private func isPlaying(on device: NearbyDevice) -> Bool {
        context.device != nil && context.castingTo == device.name
    }

    private func choose(_ device: NearbyDevice) {
        if !isPlaying(on: device) { context.actions.castToDevice(device) }
        onClose()
    }
}
