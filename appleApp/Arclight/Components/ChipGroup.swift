import Shared
import SwiftUI

struct ChipGroup: View {
    let title: String
    let chips: [(label: String, isSelected: Bool)]
    let onToggle: (Int) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            Text(title).textStyle(.bodyStrong).foregroundStyle(theme.colors.muted)
            WrapLayout(spacing: Space.xs) {
                ForEach(Array(chips.enumerated()), id: \.offset) { index, chip in
                    Button { onToggle(index) } label: {
                        FilterChipLabel(text: chip.label, isSelected: chip.isSelected)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(chip.isSelected ? .isSelected : [])
                }
            }
        }
    }
}

struct FilterGroupsView: View {
    let groups: [FilterGroup]
    let onToggle: (FilterGroupKind, Int) -> Void

    var body: some View {
        ForEach(groups, id: \.kind) { group in
            ChipGroup(title: group.title, chips: group.options.map { ($0.label, $0.isSelected) }) { onToggle(group.kind, $0) }
        }
    }
}

struct WrapLayout: Layout {
    var spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(subviews, width: proposal.width ?? .infinity)
        let height = rows.last.map { $0.y + $0.height } ?? 0
        return CGSize(width: proposal.width ?? rows.map(\.width).max() ?? 0, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for row in arrange(subviews, width: bounds.width) {
            var x = bounds.minX
            for index in row.indices {
                let size = subviews[index].sizeThatFits(.unspecified)
                subviews[index].place(at: CGPoint(x: x, y: bounds.minY + row.y), proposal: ProposedViewSize(size))
                x += size.width + spacing
            }
        }
    }

    private func arrange(_ subviews: Subviews, width: CGFloat) -> [WrapRow] {
        var rows: [WrapRow] = []
        var current = WrapRow(y: 0)
        for index in subviews.indices {
            let size = subviews[index].sizeThatFits(.unspecified)
            if !current.indices.isEmpty, current.width + spacing + size.width > width {
                rows.append(current)
                current = WrapRow(y: current.y + current.height + spacing)
            }
            current.add(index, size: size, spacing: spacing)
        }
        if !current.indices.isEmpty { rows.append(current) }
        return rows
    }
}

nonisolated private struct WrapRow {
    let y: CGFloat
    var indices: [Int] = []
    var width: CGFloat = 0
    var height: CGFloat = 0

    mutating func add(_ index: Int, size: CGSize, spacing: CGFloat) {
        width += (indices.isEmpty ? 0 : spacing) + size.width
        height = max(height, size.height)
        indices.append(index)
    }
}
