import SwiftUI

struct DenBackground: View {
    var showsAmbient = false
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
            .overlay { if showsAmbient { AmbientTop() } }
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
    @Environment(\.goHome) private var goHome

    var body: some View {
        HStack {
            if showsBackButton {
                BackButtons(onBack: onBack)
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
                Text(title).textStyle(.bodyStrong).lineLimit(1).padding(.horizontal, BackButtons.width(showsHome: showsBackButton && goHome != nil) + Space.xs)
            }
        }
    }
}

struct SectionHeader: View {
    let text: String
    var seeAll: Route?
    @Environment(\.theme) private var theme

    private static let boltHeight: CGFloat = 13
    private static let boltGap: CGFloat = 10
    private static let filamentWidth: CGFloat = 64

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            HStack(spacing: 0) {
                ArclightMark(height: Self.boltHeight).padding(.trailing, Self.boltGap)
                Text(text).textStyle(.section)
                Spacer(minLength: Space.s)
                if let seeAll {
                    NavigationLink("See all", value: seeAll)
                        .fixedSize()
                        .textStyle(.bodyStrong)
                        .foregroundStyle(theme.colors.accent)
                }
            }
            Filament(fraction: 1, thickness: 2)
                .frame(width: Self.filamentWidth)
                .padding(.leading, ArclightMark.width(height: Self.boltHeight) + Self.boltGap)
        }
    }
}

extension View {
    func backBar(title: String? = nil, action: TitleAction? = nil, inset: CGFloat = Space.xl, onBack: @escaping () -> Void) -> some View {
        modifier(BackBarModifier(title: title, action: action, inset: inset, onBack: onBack))
    }

    func denScreen(showsAmbient: Bool = false) -> some View {
        modifier(DenScreenModifier(showsAmbient: showsAmbient))
    }
}

extension EnvironmentValues {
    @Entry var drawsScreenBackground = true
    @Entry var hasTopClearance = false
}

private struct DenScreenModifier: ViewModifier {
    let showsAmbient: Bool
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
            .background { if drawsBackground { DenBackground(showsAmbient: showsAmbient) } }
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
                content.safeAreaPadding(.top, backBarHeight).fadesUnderBackBar()
                BackBar(title: title, action: action, onBack: onBack)
                    .padding(.horizontal, inset)
                    .padding(.top, Space.xs)
            }
        } else {
            content
        }
    }
}
