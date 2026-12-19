import SwiftUI

struct DenBackground: View {
    @Environment(\.theme) private var theme
    @Environment(\.isInSettingsPane) private var isInSettingsPane

    var body: some View {
        if isInSettingsPane {
            theme.colors.surface.ignoresSafeArea()
        } else {
            glowingBackground
        }
    }

    private var glowingBackground: some View {
        theme.colors.bg
            .overlay(alignment: .top) {
                GeometryReader { proxy in
                    RadialGradient(
                        colors: [theme.colors.bgRaised, .clear],
                        center: .top,
                        startRadius: 0,
                        endRadius: max(proxy.size.width * 0.8, 520)
                    )
                }
            }
            .ignoresSafeArea()
    }
}

struct TitleAction {
    let label: String
    let run: () -> Void
}

struct LargeTitle: View {
    let text: String
    var detail: String?
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(alignment: .lastTextBaseline, spacing: Space.s) {
            Text(text).textStyle(.largeTitle)
            if let detail {
                Text(detail).textStyle(.secondary).foregroundStyle(theme.colors.muted)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct BackBar: View {
    var title: String?
    var action: TitleAction?
    let onBack: () -> Void
    @Environment(\.theme) private var theme
    @Environment(\.showsBackButton) private var showsBackButton

    var body: some View {
        HStack {
            if showsBackButton {
                CircleButton(icon: .back, label: "Back", action: onBack)
            }
            Spacer()
            if let action {
                Button(action.label, action: action.run)
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
            }
        }
        .frame(minHeight: Control.iconButton)
        .overlay {
            if let title {
                Text(title).textStyle(.bodyStrong).lineLimit(1).padding(.horizontal, Control.iconButton + Space.xs)
            }
        }
    }
}

struct SectionHeader: View {
    let text: String
    var seeAll: Route?
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(text).textStyle(.section)
            Spacer()
            if let seeAll {
                NavigationLink("See all", value: seeAll)
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
            }
        }
    }
}

extension View {
    func backBar(title: String? = nil, action: TitleAction? = nil, inset: CGFloat = Space.xl, onBack: @escaping () -> Void) -> some View {
        modifier(BackBarModifier(title: title, action: action, inset: inset, onBack: onBack))
    }

    func denScreen() -> some View {
        modifier(DenScreenModifier())
    }
}

extension EnvironmentValues {
    @Entry var drawsScreenBackground = true
    @Entry var hasTopClearance = false
}

private struct DenScreenModifier: ViewModifier {
    @Environment(\.drawsScreenBackground) private var drawsBackground
    @Environment(\.hasTopClearance) private var hasTopClearance
    @Environment(\.isInSettingsPane) private var isInSettingsPane
    @Environment(\.windowLayout) private var layout

    private var topClearance: CGFloat { hasTopClearance || isInSettingsPane ? 0 : layout.topClearance }

    func body(content: Content) -> some View {
        content
            .environment(\.hasTopClearance, true)
            .safeAreaPadding(.top, topClearance)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background { if drawsBackground { DenBackground() } }
            .toolbar(.hidden, for: .navigationBar)
    }
}

private struct BackBarModifier: ViewModifier {
    let title: String?
    let action: TitleAction?
    let inset: CGFloat
    let onBack: () -> Void
    @Environment(\.showsBackButton) private var showsBackButton

    func body(content: Content) -> some View {
        if showsBackButton || title != nil || action != nil {
            ZStack(alignment: .top) {
                content.safeAreaPadding(.top, Space.xs + Control.iconButton + Space.s)
                BackBar(title: title, action: action, onBack: onBack)
                    .padding(.horizontal, inset)
                    .padding(.top, Space.xs)
            }
        } else {
            content
        }
    }
}
