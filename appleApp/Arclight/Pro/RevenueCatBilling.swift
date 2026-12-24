import Foundation
import RevenueCat
import Shared

nonisolated private let entitlement = "arclight_pro"

final class RevenueCatBilling: NSObject, StoreBilling {
    nonisolated var customerId: String { Purchases.shared.appUserID }

    static func make() -> RevenueCatBilling? {
        guard let key = Bundle.main.object(forInfoDictionaryKey: "RevenueCatAPIKey") as? String, !key.isEmpty else { return nil }
        Purchases.configure(withAPIKey: key)
        return RevenueCatBilling()
    }

    func start(onStatusChanged: @escaping (ProStatus) -> Void) {
        Task {
            for await info in Purchases.shared.customerInfoStream {
                onStatusChanged(await info.proStatus())
            }
        }
    }

    func loadPlans(onResult: @escaping (PlansResult) -> Void) {
        Task {
            do {
                let packages = try await Purchases.shared.offerings().current?.availablePackages ?? []
                var plans: [StorePlan] = []
                for package in packages {
                    if let plan = await plan(for: package) { plans.append(plan) }
                }
                onResult(plans.isEmpty ? PlansResultFailed(error: .unavailable) : PlansResultLoaded(plans: plans))
            } catch {
                onResult(PlansResultFailed(error: error.storeError))
            }
        }
    }

    func purchase(period: PlanPeriod, onResult: @escaping (PurchaseResult) -> Void) {
        Task {
            do {
                guard let package = try await Purchases.shared.offerings().current?.package(for: period) else {
                    return onResult(PurchaseResultFailed(error: .unavailable))
                }
                let result = try await Purchases.shared.purchase(package: package)
                onResult(result.userCancelled ? PurchaseResultCancelled.shared : PurchaseResultPurchased(status: await result.customerInfo.proStatus()))
            } catch ErrorCode.purchaseCancelledError {
                onResult(PurchaseResultCancelled.shared)
            } catch ErrorCode.paymentPendingError {
                onResult(PurchaseResultPending.shared)
            } catch {
                onResult(PurchaseResultFailed(error: error.storeError))
            }
        }
    }

    func restore(onResult: @escaping (RestoreResult) -> Void) {
        Task {
            do {
                let info = try await Purchases.shared.restorePurchases()
                onResult(RestoreResultRestored(status: await info.proStatus()))
            } catch {
                onResult(RestoreResultFailed(error: error.storeError))
            }
        }
    }

    nonisolated func logIn(userId: String, bringsPurchase: Bool) {
        Task {
            guard let info = try? await Purchases.shared.logIn(userId).customerInfo else { return }
            guard bringsPurchase, info.entitlements[entitlement]?.isActive != true else { return }
            _ = try? await Purchases.shared.syncPurchases()
        }
    }

    nonisolated func logOut() {
        guard !Purchases.shared.isAnonymous else { return }
        Task { _ = try? await Purchases.shared.logOut() }
    }

    private func plan(for package: Package) async -> StorePlan? {
        guard let period = package.planPeriod else { return nil }
        let product = package.storeProduct
        return StorePlan(
            period: period,
            price: product.localizedPriceString,
            amount: product.priceDecimalNumber.doubleValue,
            monthlyPrice: product.localizedPricePerMonth,
            trialDays: Int32(await trialDays(for: product))
        )
    }

    private func trialDays(for product: StoreProduct) async -> Int {
        guard let discount = product.introductoryDiscount, discount.paymentMode == .freeTrial else { return 0 }
        let eligibility = await Purchases.shared.checkTrialOrIntroDiscountEligibility(product: product)
        return eligibility.isEligible ? discount.subscriptionPeriod.days : 0
    }
}

private let endDateFormat: DateFormatter = {
    let formatter = DateFormatter()
    formatter.setLocalizedDateFormatFromTemplate("d MMM yyyy")
    return formatter
}()

private extension CustomerInfo {
    func proStatus() async -> ProStatus {
        guard let pro = entitlements[entitlement], pro.isActive else { return ProStatus.companion.Inactive }
        guard let endDate = pro.expirationDate else {
            return ProStatus(isActive: true, isLifetime: true, period: .lifetime, endsOn: nil, willRenew: false)
        }
        return ProStatus(isActive: true, isLifetime: false, period: await period(of: pro.productIdentifier), endsOn: endDateFormat.string(from: endDate), willRenew: pro.willRenew)
    }

    private func period(of productIdentifier: String) async -> PlanPeriod? {
        let packages = (try? await Purchases.shared.offerings().current?.availablePackages) ?? []
        return packages.first { $0.storeProduct.productIdentifier == productIdentifier }?.planPeriod
    }
}

private extension Offering {
    func package(for period: PlanPeriod) -> Package? {
        availablePackages.first { $0.planPeriod == period }
    }
}

private extension Package {
    var planPeriod: PlanPeriod? {
        switch packageType {
        case .annual: .yearly
        case .monthly: .monthly
        case .lifetime: .lifetime
        default: nil
        }
    }
}

private extension SubscriptionPeriod {
    var days: Int {
        switch unit {
        case .day: value
        case .week: value * 7
        case .month: value * 30
        case .year: value * 365
        @unknown default: value
        }
    }
}

private extension Error {
    var storeError: StoreError {
        switch self as? ErrorCode {
        case .networkError, .offlineConnectionError: .network
        case .purchaseNotAllowedError: .notAllowed
        case .productNotAvailableForPurchaseError, .configurationError, .storeProblemError: .unavailable
        default: .unknown
        }
    }
}
