import Shared
import SwiftUI

typealias ProStore = ViewModelStore<ProViewModel, ProState>

struct OpenPaywallAction {
    let action: () -> Void

    func callAsFunction() { action() }
}

extension EnvironmentValues {
    @Entry var openPaywall = OpenPaywallAction {}
}

struct PaywallView: View {
    let onClose: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.paywallViewModel(), state: \.state) }) { store in
            PaywallContent(store: store, onClose: onClose)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { DenBackground() }
    }
}

private struct PaywallContent: View {
    let store: ViewModelStore<PaywallViewModel, PaywallState>
    let onClose: () -> Void
    @Environment(\.theme) private var theme

    private var state: PaywallState { store.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.l) {
                CircleButton(icon: .x, label: "Close", action: onClose)
                VStack(alignment: .leading, spacing: Space.xs) {
                    Text(PaywallCopy.shared.TITLE).textStyle(.largeTitle)
                    Text(PaywallCopy.shared.SUBTITLE).textStyle(.body).foregroundStyle(theme.colors.muted)
                }
                FeatureList()
                plans
                if let message = state.message {
                    Text(message.text).textStyle(.secondary).foregroundStyle(theme.colors.accent)
                }
                actions
            }
            .frame(maxWidth: 520)
            .padding(.horizontal, Space.xl + 2)
            .padding(.vertical, Space.xl)
            .frame(maxWidth: .infinity)
        }
        .task {
            for await effect in store.viewModel.effects where effect is PaywallEffectUnlocked {
                onClose()
            }
        }
    }

    @ViewBuilder private var plans: some View {
        if state.activity == .loading && state.plans.isEmpty {
            ProgressView().tint(theme.colors.accent).frame(maxWidth: .infinity, minHeight: 120)
        } else {
            VStack(spacing: Space.s) {
                ForEach(state.plans, id: \.period) { plan in
                    PlanOption(plan: plan, isSelected: plan.period == state.selected) {
                        store.viewModel.onAction(action: PaywallActionSelect(period: plan.period))
                    }
                }
            }
        }
    }

    @ViewBuilder private var actions: some View {
        VStack(spacing: Space.xs) {
            if state.plans.isEmpty && state.activity == nil {
                Button(PaywallCopy.shared.RETRY) { store.viewModel.onAction(action: PaywallActionRetry.shared) }
                    .buttonStyle(ArclightButtonStyle())
            } else {
                Button(state.buttonLabel) { store.viewModel.onAction(action: PaywallActionPurchase.shared) }
                    .buttonStyle(ArclightButtonStyle())
                    .disabled(state.isBusy || state.selectedPlan == nil)
            }
            Button(PaywallCopy.shared.RESTORE) { store.viewModel.onAction(action: PaywallActionRestore.shared) }
                .buttonStyle(ArclightButtonStyle(kind: .ghost))
                .disabled(state.isBusy)
            Text(PaywallCopy.shared.RENEWAL_NOTE)
                .textStyle(.caption)
                .foregroundStyle(theme.colors.muted)
                .multilineTextAlignment(.center)
        }
        .padding(.top, Space.xs)
    }
}

private struct FeatureList: View {
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            ForEach(PaywallCopy.shared.features, id: \.self) { feature in
                HStack(spacing: Space.s) {
                    IconImage(.check, size: 18).foregroundStyle(theme.colors.accent)
                    Text(feature).textStyle(.bodyStrong)
                }
            }
        }
    }
}

private struct PlanOption: View {
    let plan: StorePlan
    let isSelected: Bool
    let onSelect: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: onSelect) {
            HStack(alignment: .firstTextBaseline, spacing: Space.s) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(plan.title).textStyle(.bodyStrong)
                    if let detail = plan.detail {
                        Text(detail).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                    }
                }
                Spacer()
                Text(plan.priceLabel).textStyle(.bodyStrong)
            }
            .padding(.horizontal, Space.l)
            .padding(.vertical, Space.m)
            .background(theme.colors.surface, in: .rect(cornerRadius: Radius.l))
            .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(isSelected ? theme.colors.accent : theme.colors.line, lineWidth: isSelected ? 2 : 1))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
