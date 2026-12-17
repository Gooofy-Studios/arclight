import SwiftUI

struct PickerOption {
    let title: String
    var subtitle: String?
    var icon: ArclightIcon?
    let isSelected: Bool
}

struct PickerSheet: View {
    let title: String
    let options: [PickerOption]
    let onSelect: (Int) -> Void
    @State private var height: CGFloat = 320
    @Environment(\.theme) private var theme

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                Text(title).textStyle(.title)
                ListCard {
                    ForEach(Array(options.enumerated()), id: \.offset) { index, option in
                        if index > 0 { ListDivider() }
                        Button { onSelect(index) } label: { row(option) }
                            .buttonStyle(.plain)
                    }
                }
            }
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
