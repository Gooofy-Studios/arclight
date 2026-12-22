import Shared
import UIKit

extension DeviceFacts {
    static var current: DeviceFacts {
        let device = UIDevice.current
        return DeviceFacts(appVersion: appVersion, model: modelIdentifier, system: "\(device.systemName) \(device.systemVersion)")
    }

    private static var appVersion: String {
        let info = Bundle.main.infoDictionary
        let short = info?["CFBundleShortVersionString"] as? String ?? ""
        let build = info?["CFBundleVersion"] as? String ?? ""
        return "\(short) (\(build))"
    }

    private static var modelIdentifier: String {
        var info = utsname()
        uname(&info)
        return withUnsafeBytes(of: &info.machine) { String(decoding: $0.prefix { $0 != 0 }, as: UTF8.self) }
    }
}
