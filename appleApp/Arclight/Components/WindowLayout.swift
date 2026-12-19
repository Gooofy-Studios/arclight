import SwiftUI

enum WindowTier: Comparable {
    case phone, small, medium, large
}

struct WindowLayout: Equatable {
    var size: CGSize = .zero

    var tier: WindowTier {
        switch size.width {
        case ..<600: .phone
        case ..<900: .small
        case ..<1200: .medium
        default: .large
        }
    }
    var isTablet: Bool { tier > .phone }
    var isLandscape: Bool { size.width > size.height }
    var inset: CGFloat { isTablet ? tabletInset : Space.xl }
    var contentWidth: CGFloat { size.width - inset * 2 }

    func fitColumns(minWidth: CGFloat, spacing: CGFloat, in available: CGFloat? = nil) -> Int {
        max(1, Int(((available ?? contentWidth) + spacing) / (minWidth + spacing)))
    }
}

let tabletInset: CGFloat = 40
let tabletSheetWidth: CGFloat = 480

extension EnvironmentValues {
    @Entry var windowLayout = WindowLayout()
    @Entry var showsBackButton = true
}

extension View {
    func measuresWindowLayout() -> some View {
        modifier(WindowLayoutReader())
    }
}

private struct WindowLayoutReader: ViewModifier {
    @State private var layout = WindowLayout()

    func body(content: Content) -> some View {
        content
            .environment(\.windowLayout, layout)
            .background {
                Color.clear
                    .ignoresSafeArea()
                    .onGeometryChange(for: CGSize.self, of: \.size) { layout = WindowLayout(size: $0) }
            }
    }
}
