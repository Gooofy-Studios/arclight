import UIKit

@MainActor
struct PresentedSheet {
    private let controller: UIViewController

    static var current: PresentedSheet? {
        let windows = UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }
        return windows.lazy.compactMap { $0.rootViewController?.presentedViewController }.first.map(PresentedSheet.init)
    }

    func close() {
        if !controller.isModalInPresentation { controller.dismiss(animated: true) }
    }
}
