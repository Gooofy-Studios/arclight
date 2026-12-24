import Foundation
import Sentry
import Shared

enum CrashReports {
    static var areOn: Bool { ArclightShared.shared.crashReportConsent().isGiven }

    private nonisolated static var dsn: String { Bundle.main.object(forInfoDictionaryKey: "SentryDSN") as? String ?? "" }

    static func start() {
        guard areOn, !dsn.isEmpty else { return }
        SentrySDK.start(configureOptions: reportCrashesOnly)
    }

    static func turn(on: Bool) {
        ArclightShared.shared.crashReportConsent().isGiven = on
        if on { start() } else { SentrySDK.close() }
    }

    private nonisolated static func reportCrashesOnly(_ options: Options) {
        options.dsn = "https://\(dsn)"
        #if DEBUG
        options.environment = "debug"
        #else
        options.environment = "production"
        #endif
        options.maxBreadcrumbs = 0
        options.enableAutoSessionTracking = false
        options.enableCaptureFailedRequests = false
        options.enableSwizzling = false
        options.beforeSend = withoutAddresses
    }

    private nonisolated static func withoutAddresses(_ event: Event) -> Event? {
        event.exceptions?.forEach { exception in
            exception.value = exception.value.map { CrashReportPrivacy.shared.withoutAddresses(text: $0) }
        }
        return event
    }
}
