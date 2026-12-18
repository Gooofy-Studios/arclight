import SwiftUI

struct DenBackground: View {
    @Environment(\.theme) private var theme

    var body: some View {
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

    var body: some View {
        HStack {
            CircleButton(icon: .back, label: "Back", action: onBack)
            Spacer()
            if let action {
                Button(action.label, action: action.run)
                    .textStyle(.bodyStrong)
                    .foregroundStyle(theme.colors.accent)
            }
        }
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
        ZStack(alignment: .top) {
            safeAreaPadding(.top, Space.xs + Control.iconButton + Space.s)
            BackBar(title: title, action: action, onBack: onBack)
                .padding(.horizontal, inset)
                .padding(.top, Space.xs)
        }
    }

    func denScreen() -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background { DenBackground() }
            .toolbar(.hidden, for: .navigationBar)
    }
}
