import AVKit
import SwiftUI

@MainActor
final class AirPlayPicker: ObservableObject {
    fileprivate weak var view: AVRoutePickerView?

    func present() {
        view?.subviews.lazy.compactMap { $0 as? UIButton }.first?.sendActions(for: .touchUpInside)
    }
}

struct AirPlayPickerHost: UIViewRepresentable {
    let picker: AirPlayPicker

    func makeUIView(context: Context) -> AVRoutePickerView {
        let view = AVRoutePickerView()
        view.prioritizesVideoDevices = true
        view.isHidden = true
        picker.view = view
        return view
    }

    func updateUIView(_ view: AVRoutePickerView, context: Context) {
        picker.view = view
    }
}
