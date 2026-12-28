import Shared
import SwiftUI

struct ArtworkPickerSheet: View {
    let picker: ArtworkPicker
    let send: (ItemMenuAction) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.l) {
            header
            ScrollView {
                choices.padding(.horizontal, Space.l).padding(.vertical, Space.xxs)
            }
            .id(picker.kind)
            footer
        }
        .padding(.top, Space.l)
        .denScreen()
        .interactiveDismissDisabled(picker.isSaving)
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: Space.m) {
            HStack {
                Text("Change artwork").textStyle(.title)
                Spacer()
                CircleButton(icon: .x, label: "Close") { send(ItemMenuActionCloseArtworkPicker.shared) }
            }
            Text(picker.note).textStyle(.secondary).foregroundStyle(theme.colors.muted)
            SegmentedControl(options: ArtworkKind.allCases.map { (value: $0, label: $0.label) }, selection: kind)
                .disabled(picker.isSaving)
        }
        .padding(.horizontal, Space.l)
    }

    @ViewBuilder
    private var choices: some View {
        if let options = picker.options {
            if options.isEmpty {
                EmptyState(title: picker.emptyMessage, message: nil)
            } else {
                grid(options)
            }
        } else if let error = picker.error {
            ErrorCard(message: error) { send(ItemMenuActionSelectArtworkKind(kind: picker.kind)) }
        } else {
            LoadingDial()
        }
    }

    private func grid(_ options: [ArtworkOption]) -> some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: picker.kind.tileMinWidth), spacing: Space.s)], spacing: Space.s) {
            ForEach(Array(options.enumerated()), id: \.offset) { index, option in
                Button { send(ItemMenuActionSelectArtwork(option: option)) } label: {
                    ArtworkTile(option: option, kind: picker.kind, isSelected: option == picker.selected)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("\(picker.kind.label) \(index + 1)")
                .accessibilityAddTraits(option == picker.selected ? .isSelected : [])
            }
        }
        .disabled(picker.isSaving)
    }

    private var footer: some View {
        VStack(spacing: Space.m) {
            if picker.options != nil, let error = picker.error {
                Text(error).textStyle(.secondary).foregroundStyle(theme.colors.danger).multilineTextAlignment(.center)
            }
            if picker.asksForServers { serverChoice }
            Button(picker.applyLabel) { send(ItemMenuActionApplyArtwork.shared) }
                .buttonStyle(ArclightButtonStyle(isLoading: picker.isSaving))
                .disabled(!picker.canApply)
        }
        .padding(.horizontal, Space.l)
        .padding(.bottom, Space.l)
    }

    private var serverChoice: some View {
        ChipGroup(title: "Save to", chips: picker.servers.map { ($0.name, $0.isSelected) }) {
            send(ItemMenuActionToggleArtworkServer(sourceId: picker.servers[$0].sourceId))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .disabled(picker.isSaving)
    }

    private var kind: Binding<ArtworkKind> {
        Binding(get: { picker.kind }, set: { send(ItemMenuActionSelectArtworkKind(kind: $0)) })
    }
}

private struct ArtworkTile: View {
    private static var logoHeight: CGFloat { 56 }

    let option: ArtworkOption
    let kind: ArtworkKind
    let isSelected: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        artwork
            .overlay { if isSelected { RoundedRectangle(cornerRadius: Radius.m).strokeBorder(theme.colors.accent, lineWidth: 3) } }
            .overlay(alignment: .topTrailing) { if isSelected { WatchedTick().padding(Space.xs) } }
            .contentShape(.rect)
    }

    @ViewBuilder
    private var artwork: some View {
        if kind == .logo {
            theme.colors.raised
                .aspectRatio(kind.tileRatio, contentMode: .fit)
                .overlay { LogoImage(url: option.previewUrl, title: "", maxHeight: Self.logoHeight, background: theme.colors.raised).padding(Space.s) }
                .clipShape(.rect(cornerRadius: Radius.m))
        } else {
            Artwork(imageUrl: option.previewUrl, aspectRatio: kind.tileRatio)
        }
    }
}

private extension ArtworkKind {
    var tileRatio: CGFloat { self == .poster ? posterRatio : 16 / 9 }
    var tileMinWidth: CGFloat { self == .poster ? 104 : 150 }
}
