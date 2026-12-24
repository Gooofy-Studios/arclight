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

extension View {
    func paywallSheet(isPresented: Binding<Bool>, pro: ProStore) -> some View {
        modifier(PaywallSheet(isPresented: isPresented, pro: pro))
    }
}

private struct PaywallSheet: ViewModifier {
    @Binding var isPresented: Bool
    let pro: ProStore
    @Environment(\.windowLayout) private var layout

    func body(content: Content) -> some View {
        content.sheet(isPresented: $isPresented) {
            if layout.tier >= .medium, layout.isLandscape {
                paywall
                    .frame(
                        idealWidth: tabletPaywallWidth,
                        maxWidth: .infinity,
                        idealHeight: min(layout.size.height - Space.xxl * 2, tabletPaywallMaxHeight),
                        maxHeight: .infinity
                    )
                    .presentationSizing(.fitted)
            } else {
                paywall
            }
        }
    }

    private var paywall: some View {
        PaywallView(pro: pro) { isPresented = false }
    }
}

struct PaywallView: View {
    let pro: ProStore
    let onClose: () -> Void
    @State private var path: [Route] = []

    var body: some View {
        NavigationStack(path: $path) {
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.paywallViewModel(), state: \.state) }) { store in
                WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { account in
                    PaywallContent(store: store, offersAccount: account.state.isAvailable && account.state.account == nil, onClose: onClose) {
                        path.append(.account)
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background { DenBackground().ignoresSafeArea() }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: Route.self) { _ in AccountView(pro: pro) }
        }
        .environment(\.openPaywall, OpenPaywallAction { path = [] })
        .onChange(of: pro.state.status.isActive) { _, isActive in
            if isActive { onClose() }
        }
    }
}

private struct PaywallContent: View {
    let store: ViewModelStore<PaywallViewModel, PaywallState>
    let offersAccount: Bool
    let onClose: () -> Void
    let onEnterAccount: () -> Void
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    private var state: PaywallState { store.state }

    var body: some View {
        Group {
            if layout.tier >= .medium, layout.isLandscape {
                sideBySide
            } else {
                stacked
            }
        }
        .task {
            for await effect in store.viewModel.effects where effect is PaywallEffectUnlocked {
                onClose()
            }
        }
    }

    private var stacked: some View {
        ScrollView {
            VStack(spacing: 0) {
                closeButton
                header(alignment: .center)
                FeatureList().padding(.top, Space.xl).padding(.horizontal, Space.xs)
                purchase.padding(.top, Space.xl)
            }
            .frame(maxWidth: 520)
            .padding(.horizontal, Space.l)
            .padding(.vertical, Space.xs)
            .frame(maxWidth: .infinity)
        }
    }

    private var sideBySide: some View {
        HStack(alignment: .top, spacing: 0) {
            VStack(alignment: .leading, spacing: 0) {
                header(alignment: .leading)
                FeatureList().padding(.top, Space.xl)
            }
            .padding(.horizontal, 36)
            .padding(.vertical, 40)
            .frame(width: 360, alignment: .leading)
            .frame(maxHeight: .infinity, alignment: .top)
            .background(alignment: .topLeading) {
                RadialGradient(colors: [theme.colors.accent.opacity(0.3), .clear], center: .topLeading, startRadius: 0, endRadius: 420)
                    .ignoresSafeArea()
            }
            ScrollView {
                VStack(spacing: 0) {
                    closeButton
                    purchase.padding(.top, Space.l)
                }
                .padding(.horizontal, 36)
                .padding(.top, 40)
                .padding(.bottom, 34)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
        .frame(maxHeight: .infinity, alignment: .top)
    }

    private var closeButton: some View {
        CircleButton(icon: .x, label: "Close", action: onClose)
            .frame(maxWidth: .infinity, alignment: .trailing)
    }

    private var purchase: some View {
        VStack(spacing: 0) {
            plans
            if let message = state.message {
                Text(message.text).textStyle(.secondary).foregroundStyle(theme.colors.accent).padding(.top, Space.xs)
            }
            actions.padding(.top, Space.l)
        }
    }

    private func header(alignment: HorizontalAlignment) -> some View {
        VStack(alignment: alignment, spacing: 0) {
            AppTile(size: alignment == .center ? 84 : 80)
            Text(PaywallCopy.shared.TITLE).textStyle(.largeTitle).padding(.top, Space.l)
            Text(PaywallCopy.shared.SUBTITLE)
                .textStyle(.body)
                .foregroundStyle(theme.colors.muted)
                .multilineTextAlignment(alignment == .center ? .center : .leading)
                .padding(.horizontal, alignment == .center ? Space.s : 0)
                .padding(.top, 6)
        }
    }

    @ViewBuilder private var plans: some View {
        if state.activity == .loading && state.plans.isEmpty {
            LoadingDial().frame(minHeight: 120)
        } else {
            VStack(spacing: 10) {
                ForEach(state.plans, id: \.period) { plan in
                    PlanOption(plan: plan, save: state.saveLabel(plan: plan), isSelected: plan.period == state.selected) {
                        store.viewModel.onAction(action: PaywallActionSelect(period: plan.period))
                    }
                }
            }
        }
    }

    private var actions: some View {
        VStack(spacing: 14) {
            if state.plans.isEmpty && state.activity == nil {
                Button(PaywallCopy.shared.RETRY) { store.viewModel.onAction(action: PaywallActionRetry.shared) }
                    .buttonStyle(ArclightButtonStyle())
            } else {
                Button(state.buttonLabel) { store.viewModel.onAction(action: PaywallActionPurchase.shared) }
                    .buttonStyle(ArclightButtonStyle(isLoading: state.activity == .purchasing))
                    .disabled(state.isBusy || state.selectedPlan == nil)
            }
            HStack(spacing: Space.l) {
                if offersAccount {
                    Button(PaywallCopy.shared.ENTER_ACCOUNT, action: onEnterAccount)
                        .fontWeight(.semibold)
                        .foregroundStyle(theme.colors.accent)
                }
                Button(PaywallCopy.shared.RESTORE) { store.viewModel.onAction(action: PaywallActionRestore.shared) }
                    .foregroundStyle(theme.colors.muted)
                    .showsProgress(state.activity == .restoring, tint: theme.colors.muted)
                    .disabled(state.isBusy)
            }
            .textStyle(.secondary)
            .buttonStyle(.plain)
            if offersAccount {
                Text(PaywallCopy.shared.ACCOUNT_HINT)
                    .textStyle(.caption)
                    .foregroundStyle(theme.colors.muted)
                    .multilineTextAlignment(.center)
            }
            Text(PaywallCopy.shared.RENEWAL_NOTE)
                .textStyle(.caption)
                .foregroundStyle(theme.colors.muted)
                .multilineTextAlignment(.center)
            HStack(spacing: Space.l) {
                Link(PaywallCopy.shared.TERMS, destination: URL(string: ArclightLinks.shared.APPLE_TERMS)!)
                Link(PaywallCopy.shared.PRIVACY, destination: URL(string: ArclightLinks.shared.PRIVACY)!)
            }
            .textStyle(.caption)
            .foregroundStyle(theme.colors.muted)
        }
    }
}

private let tabletPaywallWidth: CGFloat = 860
private let tabletPaywallMaxHeight: CGFloat = 600

private struct FeatureList: View {
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 11) {
            ForEach(PaywallCopy.shared.features, id: \.self) { feature in
                HStack(alignment: .firstTextBaseline, spacing: Space.s) {
                    IconImage(.checkCircle, size: 18).foregroundStyle(theme.colors.accent).alignmentGuide(.firstTextBaseline) { $0[.bottom] - 4 }
                    Text(feature).textStyle(.body)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct PlanOption: View {
    let plan: StorePlan
    let save: String?
    let isSelected: Bool
    let onSelect: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: onSelect) {
            HStack(spacing: 14) {
                RadioMark(isSelected: isSelected)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(plan.title).textStyle(.bodyStrong).fontWeight(.bold)
                        if let save { SaveBadge(text: save) }
                    }
                    Text(plan.detail).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                }
                Spacer(minLength: Space.xs)
                VStack(alignment: .trailing, spacing: 0) {
                    Text(plan.price).textStyle(.bodyStrong).fontWeight(.bold)
                    Text(plan.priceUnit).textStyle(.caption).foregroundStyle(theme.colors.muted)
                }
            }
            .padding(.horizontal, Space.l)
            .padding(.vertical, Space.m)
            .background(theme.colors.surface, in: .rect(cornerRadius: Radius.l))
            .overlay(RoundedRectangle(cornerRadius: Radius.l).stroke(isSelected ? theme.colors.accent : theme.colors.line, lineWidth: isSelected ? 2 : 1))
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct RadioMark: View {
    let isSelected: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        Circle()
            .strokeBorder(isSelected ? theme.colors.accent : theme.colors.muted, lineWidth: 2)
            .frame(width: 22, height: 22)
            .overlay { if isSelected { Circle().fill(theme.colors.accent).frame(width: 10, height: 10) } }
    }
}

private struct SaveBadge: View {
    let text: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(text.uppercased())
            .font(.custom(TextToken.caption.fontFamily, size: 10.5).weight(.heavy))
            .foregroundStyle(theme.colors.onAccent)
            .padding(.horizontal, Space.xs)
            .padding(.vertical, 3)
            .background(theme.colors.accent, in: Capsule())
    }
}
