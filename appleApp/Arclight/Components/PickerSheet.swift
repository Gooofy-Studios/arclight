import SwiftUI

struct PickerOption {
    let title: String
    var subtitle: String?
    var icon: ArclightIcon?
    let isSelected: Bool
    var isEnabled = true
}

struct PickerSheet: View {
    let title: String
    var message: String?
    let options: [PickerOption]
    let onSelect: (Int) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xl) {
            VStack(alignment: .leading, spacing: Space.s) {
                Text(title).textStyle(.title)
                if let message {
                    Text(message).textStyle(.body).foregroundStyle(theme.colors.muted)
                }
            }
            ListCard {
                ForEach(Array(options.enumerated()), id: \.offset) { index, option in
                    if index > 0 { ListDivider() }
                    Button { onSelect(index) } label: { row(option) }
                        .buttonStyle(.plain)
                        .disabled(!option.isEnabled)
                        .opacity(option.isEnabled ? 1 : 0.45)
                }
            }
        }
        .fittedSheet()
    }

    private func row(_ option: PickerOption) -> some View {
        ListRow(title: option.title, subtitle: option.subtitle, value: nil, showsChevron: false) {
            if let icon = option.icon {
                IconTile(icon: icon)
            }
        } trailing: {
            if option.isSelected {
                IconImage(.check, size: 18).foregroundStyle(theme.colors.accent)
            }
        }
    }
}

extension View {
    func fittedSheet() -> some View {
        modifier(FittedSheet())
    }
}

private struct FittedSheet: ViewModifier {
    @State private var height: CGFloat = 320

    func body(content: Content) -> some View {
        ScrollView {
            content
                .padding(Space.l)
                .padding(.top, Space.s)
                .background {
                    GeometryReader { proxy in
                        Color.clear.onChange(of: proxy.size.height, initial: true) { _, measured in height = measured }
                    }
                }
        }
        .scrollBounceBehavior(.basedOnSize)
        .presentationDetents([.height(height)])
        .presentationDragIndicator(.visible)
        .denScreen()
    }
}
