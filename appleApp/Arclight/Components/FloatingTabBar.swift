import SwiftUI

struct TabItem<Value: Hashable>: Identifiable {
    let value: Value
    let label: String
    let icon: ArclightIcon

    var id: Value { value }
}

struct FloatingTabBar<Value: Hashable>: View {
    let tabs: [TabItem<Value>]
    @Binding var selection: Value
    var showsAllLabels = false
    var glitches = true
    @Namespace private var pill
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 6) {
            ForEach(tabs) { tab in
                tabButton(tab)
            }
        }
        .padding(7)
        .background(.ultraThinMaterial, in: Capsule())
        .background(theme.colors.glass, in: Capsule())
        .overlay(Capsule().stroke(theme.colors.line))
        .glitchArrival(on: selection, isEnabled: glitches)
        .shadow(color: theme.colors.shadow, radius: 18, y: 14)
    }

    private func tabButton(_ tab: TabItem<Value>) -> some View {
        let isSelected = tab.value == selection
        let showsLabel = isSelected || showsAllLabels
        return Button {
            withAnimation(.snappy) { selection = tab.value }
        } label: {
            HStack(spacing: 8) {
                IconImage(tab.icon, size: 23)
                if showsLabel { Text(tab.label).textStyle(.bodyStrong) }
            }
            .foregroundStyle(isSelected ? theme.colors.onAccent : theme.colors.muted)
            .padding(.horizontal, showsLabel ? 17 : 13)
            .frame(minWidth: Control.tab, minHeight: Control.tab)
            .background {
                if isSelected {
                    Capsule()
                        .fill(theme.colors.accent)
                        .overlay(Capsule().stroke(theme.colors.accentBright.opacity(0.4)))
                        .shadow(color: theme.colors.accent.opacity(0.33), radius: 11, y: 6)
                        .matchedGeometryEffect(id: "pill", in: pill)
                }
            }
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(tab.label)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
