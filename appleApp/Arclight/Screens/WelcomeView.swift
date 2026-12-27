import Shared
import SwiftUI

private typealias WelcomeStore = ViewModelStore<WelcomeViewModel, WelcomeState>

struct WelcomeView: View {
    let pro: ProStore
    let onFinished: () -> Void

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.welcomeViewModel(), state: \.state) }) { store in
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { account in
                WelcomeSteps(store: store, account: account, pro: pro, onFinished: onFinished)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { DenBackground().ignoresSafeArea() }
    }
}

private struct WelcomeSteps: View {
    let store: WelcomeStore
    let account: AccountStore
    let pro: ProStore
    let onFinished: () -> Void
    @State private var addsServer = false
    @State private var showsPaywall = false

    var body: some View {
        NavigationStack {
            WelcomeStart(offersSignIn: store.state.offersSignIn, onAddServer: addServer) { send(WelcomeActionEnterNumber.shared) }
                .welcomeBackground()
                .navigationDestination(isPresented: isPastStart) { signInSteps.welcomeBackground() }
        }
        .switchAccountDialog(account)
        .sheet(isPresented: $addsServer) {
            AddServerView(onClose: { addsServer = false }, onFinished: onFinished)
        }
        .paywallSheet(isPresented: $showsPaywall, pro: pro)
        .onChange(of: isFinished, initial: true) { _, isFinished in
            if isFinished { onFinished() }
        }
    }

    private var signInSteps: some View {
        Group {
            if store.state.step == .fetching || store.state.step == .stuck {
                serverSteps.disablesSwipeBack()
            } else {
                WelcomeSignIn(account: account) { send(WelcomeActionBack.shared) }
            }
        }
        .animation(.easeInOut(duration: 0.25), value: store.state.step)
    }

    @ViewBuilder private var serverSteps: some View {
        if let problem = store.state.problem {
            FetchProblem(problem: problem, onFix: { fix(problem) }, onAddServer: addServer)
        } else {
            FetchingServers()
        }
    }

    private var isPastStart: Binding<Bool> {
        Binding(
            get: { store.state.step != .start },
            set: { if !$0, store.state.step == .signIn { send(WelcomeActionBack.shared) } }
        )
    }

    private var isFinished: Bool { store.state.hasServers && !addsServer }

    private func addServer() { addsServer = true }

    private func fix(_ problem: WelcomeProblem) {
        if problem == .needsPro, !pro.state.isPro { showsPaywall = true } else { send(WelcomeActionRetry.shared) }
    }

    private func send(_ action: WelcomeAction) {
        store.viewModel.onAction(action: action)
    }
}

private extension View {
    func welcomeBackground() -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity)
            .background { DenBackground().ignoresSafeArea() }
            .toolbar(.hidden, for: .navigationBar)
    }
}

private struct WelcomeStart: View {
    private static let name = TextToken(fontFamily: TextToken.largeTitle.fontFamily, weight: TextToken.largeTitle.weight, size: 40, lineHeight: 1.1)

    let offersSignIn: Bool
    let onAddServer: () -> Void
    let onSignIn: () -> Void
    @Environment(\.windowLayout) private var layout

    var body: some View {
        WelcomePage {
            AppTile(size: 120)
            Text(WelcomeCopy.shared.NAME).textStyle(Self.name).padding(.top, 34)
            MutedText(text: WelcomeCopy.shared.tagline(isTablet: layout.isTablet)).padding(.top, 14)
        } actions: {
            Button(WelcomeCopy.shared.ADD_SERVER, action: onAddServer).buttonStyle(ArclightButtonStyle())
            if offersSignIn { SignInLink(action: onSignIn) }
        }
    }
}

private struct SignInLink: View {
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            (Text(WelcomeCopy.shared.HAS_ACCOUNT + " ") + Text(WelcomeCopy.shared.ENTER_NUMBER).fontWeight(.semibold).foregroundStyle(theme.colors.accent))
                .textStyle(.secondary)
                .foregroundStyle(theme.colors.muted)
                .multilineTextAlignment(.center)
                .padding(Space.s)
                .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }
}

private struct WelcomeSignIn: View {
    let account: AccountStore
    let onBack: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.l) {
                CircleButton(icon: .back, label: "Back", action: onBack)
                VStack(alignment: .leading, spacing: Space.xs) {
                    Text(WelcomeCopy.shared.SIGN_IN_TITLE).textStyle(.largeTitle)
                    Text(WelcomeCopy.shared.SIGN_IN_MESSAGE).textStyle(.body).foregroundStyle(theme.colors.muted)
                }
                AccountNumberForm(store: account, label: WelcomeCopy.shared.NUMBER_LABEL, kind: .primary)
                if let error = account.state.error {
                    AccountMessage(text: error.text, isError: true)
                }
            }
            .frame(maxWidth: 520)
            .padding(.horizontal, Space.xl + 2)
            .padding(.vertical, Space.xl)
            .frame(maxWidth: .infinity)
        }
    }
}

private struct FetchingServers: View {
    var body: some View {
        WelcomePage {
            LoadingNotice(title: WelcomeCopy.shared.FETCHING_TITLE, message: WelcomeCopy.shared.FETCHING_MESSAGE)
        } actions: {
            EmptyView()
        }
    }
}

struct LibraryLoading: View {
    static let pageTop: CGFloat = 120

    var body: some View {
        LoadingNotice(title: HomeCopy.shared.LOADING_TITLE, message: HomeCopy.shared.LOADING_MESSAGE)
            .padding(.horizontal, Space.xl)
    }
}

struct LoadingNotice: View {
    let title: String
    let message: String

    var body: some View {
        VStack(spacing: 0) {
            LoadingDial()
            WelcomeHeading(title: title, message: message)
        }
    }
}

private struct FetchProblem: View {
    let problem: WelcomeProblem
    let onFix: () -> Void
    let onAddServer: () -> Void

    var body: some View {
        WelcomePage {
            AppTile(size: 84)
            WelcomeHeading(title: problem.title, message: problem.message)
        } actions: {
            if let fix = problem.fix {
                Button(fix, action: onFix).buttonStyle(ArclightButtonStyle())
            }
            Button(WelcomeCopy.shared.ADD_SERVER, action: onAddServer)
                .buttonStyle(ArclightButtonStyle(kind: problem.fix == nil ? .primary : .secondary))
        }
    }
}

private struct WelcomeHeading: View {
    let title: String
    let message: String

    var body: some View {
        Text(title).textStyle(.largeTitle).multilineTextAlignment(.center).padding(.top, Space.xl)
        MutedText(text: message).padding(.top, Space.xs)
    }
}

private struct MutedText: View {
    let text: String
    @Environment(\.theme) private var theme

    var body: some View {
        Text(text).textStyle(.body).foregroundStyle(theme.colors.muted).multilineTextAlignment(.center)
    }
}

private struct WelcomePage<Content: View, Actions: View>: View {
    private static var maxWidth: CGFloat { 420 }
    private static var contentTop: CGFloat { 0.14 }

    @ViewBuilder let content: () -> Content
    @ViewBuilder let actions: () -> Actions

    var body: some View {
        GeometryReader { proxy in
            ScrollView {
                VStack(spacing: 0) {
                    VStack(spacing: 0, content: content).padding(.top, proxy.size.height * Self.contentTop)
                    Spacer(minLength: Space.xl)
                    VStack(spacing: Space.s, content: actions)
                }
                .padding(.horizontal, 30)
                .padding(.vertical, Space.xl)
                .frame(maxWidth: Self.maxWidth, minHeight: proxy.size.height)
                .frame(maxWidth: .infinity)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
    }
}
