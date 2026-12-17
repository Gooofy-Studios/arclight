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

struct LargeTitle: View {
    let text: String
    var detail: String?
    var onBack: (() -> Void)?
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            if let onBack {
                CircleButton(icon: .back, label: "Back", action: onBack)
            }
            HStack(alignment: .lastTextBaseline, spacing: Space.s) {
                Text(text).textStyle(.largeTitle)
                if let detail {
                    Text(detail).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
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
    func denScreen() -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background { DenBackground() }
            .toolbar(.hidden, for: .navigationBar)
    }
}
