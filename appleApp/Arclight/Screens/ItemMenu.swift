import Shared
import SwiftUI

typealias ItemMenuStore = ViewModelStore<ItemMenuViewModel, ItemMenuState>

struct NavigateAction {
    let action: (Route) -> Void

    func callAsFunction(_ route: Route) { action(route) }
}

struct ShowItemMenuAction {
    let action: (ItemMenu, MenuArtwork) -> Void

    func callAsFunction(_ menu: ItemMenu, from artwork: MenuArtwork) { action(menu, artwork) }
}

struct ItemMenuSender {
    let action: (ItemMenuAction) -> Void

    func callAsFunction(_ action: ItemMenuAction) { self.action(action) }

    func select(_ entry: ItemMenuEntry, for item: MediaItem) {
        action(ItemMenuActionSelect(menu: ItemMenu(item: item, row: nil), entry: entry))
    }
}

struct MenuArtwork: Equatable {
    var frame: CGRect
    var pressedFrame: CGRect?
    let imageUrl: String?
    let collageUrls: [String]
    let ratio: CGFloat
    let radius: CGFloat
}

extension EnvironmentValues {
    @Entry var navigate = NavigateAction { _ in }
    @Entry var showItemMenu = ShowItemMenuAction { _, _ in }
    @Entry var sendItemMenu = ItemMenuSender { _ in }
    @Entry var itemMenuSourceID: String?
    @Entry var presentedItemMenuID: String?
}

extension View {
    func itemMenuHost(_ store: ItemMenuStore, bottomInset: CGFloat) -> some View {
        modifier(ItemMenuHost(store: store, bottomInset: bottomInset))
    }

    func itemMenuArtwork(imageUrl: String?, collageUrls: [String], ratio: CGFloat, radius: CGFloat) -> some View {
        modifier(ItemMenuArtworkSource(imageUrl: imageUrl, collageUrls: collageUrls, ratio: ratio, radius: radius))
    }
}

struct ItemButton<Label: View>: View {
    let item: MediaItem
    var row: HomeRow?
    let route: Route
    @ViewBuilder let label: () -> Label
    @State private var frame = CGRect.zero
    @State private var artwork: MenuArtwork?
    @State private var isPressing = false
    @State private var isHovered = false
    @Environment(\.navigate) private var navigate
    @Environment(\.showItemMenu) private var showItemMenu
    @Environment(\.presentedItemMenuID) private var presentedID

    var body: some View {
        label()
            .environment(\.itemMenuSourceID, item.listId)
            .opacity(presentedID == item.listId ? 0 : 1)
            .onPreferenceChange(MenuArtworkKey.self) { artwork = $0 }
            .background {
                GeometryReader { proxy in
                    Color.clear.preference(key: LabelFrameKey.self, value: proxy.frame(in: .global))
                }
            }
            .onPreferenceChange(LabelFrameKey.self) { frame = $0 }
            .titleZoomSource(route)
            .scaleEffect(isPressing ? PressFeel.scale : isHovered ? PressFeel.hoverScale : 1)
            .animation(.easeOut(duration: 0.15), value: isHovered)
            .contentShape(.rect)
            .onHover { isHovered = $0 }
            .onTapGesture { navigate(route) }
            .onLongPressGesture(minimumDuration: PressFeel.duration, perform: showMenu) { pressing in
                withAnimation(pressing ? .easeOut(duration: PressFeel.duration) : .spring(duration: 0.3)) { isPressing = pressing }
            }
            .accessibilityAddTraits(.isButton)
            .accessibilityAction(named: "More options", showMenu)
    }

    private func showMenu() {
        var source = artwork ?? fallbackArtwork
        source.pressedFrame = source.frame.scaled(by: isPressing ? PressFeel.scale : 1, around: CGPoint(x: frame.midX, y: frame.midY))
        showItemMenu(ItemMenu(item: item, row: row), from: source)
    }

    private var fallbackArtwork: MenuArtwork {
        MenuArtwork(frame: frame, imageUrl: item.posterUrl ?? item.thumbUrl, collageUrls: item.collageUrls, ratio: posterRatio, radius: Radius.m)
    }
}

private enum LiftedArtwork {
    static let radius: CGFloat = 20
}

private enum PressFeel {
    static let scale: CGFloat = 0.94
    static let hoverScale: CGFloat = 1.03
    static let duration: Double = 0.4
}

private extension CGRect {
    func scaled(by scale: CGFloat, around anchor: CGPoint) -> CGRect {
        CGRect(
            x: anchor.x + (minX - anchor.x) * scale,
            y: anchor.y + (minY - anchor.y) * scale,
            width: width * scale,
            height: height * scale
        )
    }
}

private struct LabelFrameKey: PreferenceKey {
    static let defaultValue = CGRect.zero

    static func reduce(value: inout CGRect, nextValue: () -> CGRect) {
        value = nextValue()
    }
}

private struct MenuArtworkKey: PreferenceKey {
    static let defaultValue: MenuArtwork? = nil

    static func reduce(value: inout MenuArtwork?, nextValue: () -> MenuArtwork?) {
        value = value ?? nextValue()
    }
}

private struct ItemMenuArtworkSource: ViewModifier {
    let imageUrl: String?
    let collageUrls: [String]
    let ratio: CGFloat
    let radius: CGFloat
    @Environment(\.itemMenuSourceID) private var sourceID

    func body(content: Content) -> some View {
        if sourceID != nil {
            content
                .overlay {
                    GeometryReader { proxy in
                        Color.clear.preference(key: MenuArtworkKey.self, value: artwork(in: proxy.frame(in: .global)))
                    }
                }
        } else {
            content
        }
    }

    private func artwork(in frame: CGRect) -> MenuArtwork {
        MenuArtwork(frame: frame, imageUrl: imageUrl, collageUrls: collageUrls, ratio: ratio, radius: radius)
    }
}

private struct PresentedMenu {
    let menu: ItemMenu
    let source: MenuArtwork
}

private struct ItemMenuHost: ViewModifier {
    let store: ItemMenuStore
    let bottomInset: CGFloat
    @State private var presented: PresentedMenu?
    @State private var isLifted = false
    @Environment(\.navigate) private var navigate

    func body(content: Content) -> some View {
        content
            .environment(\.showItemMenu, ShowItemMenuAction { presented = PresentedMenu(menu: $0, source: $1) })
            .environment(\.sendItemMenu, ItemMenuSender { store.viewModel.onAction(action: $0) })
            .environment(\.presentedItemMenuID, presented?.menu.item.listId)
            .overlay {
                if presented != nil {
                    ZStack {
                        Rectangle().fill(.ultraThinMaterial)
                        StaticTexture(density: 0.5, alpha: 0.1, seed: 2)
                    }
                    .ignoresSafeArea()
                    .opacity(isLifted ? 1 : 0)
                    .allowsHitTesting(false)
                }
            }
            .overlay {
                if let presented {
                    ItemMenuOverlay(
                        presented: presented,
                        isLifted: isLifted,
                        onReady: lift,
                        onSelect: { select($0, in: presented.menu) },
                        onDismiss: dismiss
                    )
                    .allowsHitTesting(isLifted)
                    .background { Button("Close", action: dismiss).keyboardShortcut(.escape, modifiers: []).hidden() }
                }
            }
            .sensoryFeedback(.impact, trigger: presented?.menu.item.listId) { _, new in new != nil }
            .overlay(alignment: .bottom) {
                if let notice = store.state.notice {
                    Toast(text: notice.text, actionLabel: notice.canUndo ? "Undo" : nil) {
                        store.viewModel.onAction(action: ItemMenuActionUndo.shared)
                    }
                    .padding(.bottom, bottomInset)
                }
            }
            .animation(.snappy, value: store.state.notice)
            .sheet(isPresented: Binding(get: { store.state.picker != nil }, set: { if !$0 { close() } })) {
                if let picker = store.state.picker {
                    CollectionPickerSheet(picker: picker, send: { store.viewModel.onAction(action: $0) })
                        .presentationDetents([.medium, .large])
                }
            }
            .bottomSheet(item: store.state.watchPrompt, onDismiss: dismissWatchPrompt) { prompt in
                WatchPromptSheet(prompt: prompt) { store.viewModel.onAction(action: ItemMenuActionAnswerWatchPrompt(includeOthers: $0)) }
            }
    }

    private func lift() {
        guard !isLifted else { return }
        withAnimation(.spring(duration: 0.42, bounce: 0.16)) { isLifted = true }
    }

    private func dismiss() {
        withAnimation(.spring(duration: 0.34, bounce: 0)) { isLifted = false } completion: { presented = nil }
    }

    private func select(_ entry: ItemMenuEntry, in menu: ItemMenu) {
        switch entry {
        case .play: leave(to: Route(playing: menu.item))
        case .showDetails: leave(to: Route(opening: menu.item))
        default:
            dismiss()
            store.viewModel.onAction(action: ItemMenuActionSelect(menu: menu, entry: entry))
        }
    }

    private func leave(to route: Route) {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction) {
            isLifted = false
            presented = nil
        }
        navigate(route)
    }

    private func close() {
        store.viewModel.onAction(action: ItemMenuActionClosePicker.shared)
    }

    private func dismissWatchPrompt() {
        store.viewModel.onAction(action: ItemMenuActionDismissWatchPrompt.shared)
    }
}

private struct ItemMenuOverlay: View {
    let presented: PresentedMenu
    let isLifted: Bool
    let onReady: () -> Void
    let onSelect: (ItemMenuEntry) -> Void
    let onDismiss: () -> Void
    @State private var target: CGRect?
    @State private var hasLifted = false

    private var source: MenuArtwork { presented.source }
    private var liftedSize: CGSize {
        let width: CGFloat = source.ratio > 1.3 ? 270 : (source.ratio > 0.9 ? 200 : 150)
        return CGSize(width: width, height: width / source.ratio)
    }

    var body: some View {
        ZStack(alignment: .leading) {
            Color.black.opacity(isLifted ? 0.4 : 0).ignoresSafeArea().onTapGesture(perform: onDismiss)
            VStack(alignment: .leading, spacing: Space.m) {
                GeometryReader { proxy in
                    Color.clear.onAppear { measured(proxy.frame(in: .global)) }
                }
                .frame(width: liftedSize.width, height: liftedSize.height)
                MenuCard(menu: presented.menu, onSelect: onSelect)
                    .opacity(isLifted ? 1 : 0)
                    .scaleEffect(isLifted ? 1 : 0.85, anchor: .topLeading)
            }
            .padding(.horizontal, 40)
        }
        .overlay {
            ZStack(alignment: .topLeading) {
                Color.clear
                artwork
            }
            .ignoresSafeArea()
            .allowsHitTesting(false)
        }
    }

    private var artwork: some View {
        let lifted = target ?? source.frame
        let resting = hasLifted ? source.frame : (source.pressedFrame ?? source.frame)
        let frame = isLifted ? lifted : resting
        let scale = lifted.width > 0 ? frame.width / lifted.width : 1
        return Artwork(imageUrl: source.imageUrl, collageUrls: source.collageUrls, aspectRatio: source.ratio, radius: LiftedArtwork.radius)
            .frame(width: lifted.width, height: lifted.height)
            .shadow(color: .black.opacity(0.5), radius: 24, y: 20)
            .scaleEffect(scale, anchor: .topLeading)
            .offset(x: frame.minX, y: frame.minY)
    }

    private func measured(_ frame: CGRect) {
        target = frame
        onReady()
        hasLifted = true
    }
}

private struct MenuCard: View {
    let menu: ItemMenu
    let onSelect: (ItemMenuEntry) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 0) {
            ForEach(Array(menu.entries.enumerated()), id: \.offset) { index, entry in
                if index > 0 { ListDivider() }
                Button { onSelect(entry) } label: { row(entry) }
                    .buttonStyle(.plain)
            }
        }
        .frame(width: 270)
        .background(.ultraThinMaterial, in: .rect(cornerRadius: 22))
        .background(theme.colors.surface.opacity(0.92), in: .rect(cornerRadius: 22))
        .overlay(RoundedRectangle(cornerRadius: 22).stroke(theme.colors.line))
        .shadow(color: .black.opacity(0.5), radius: 25, y: 20)
    }

    private func row(_ entry: ItemMenuEntry) -> some View {
        let color = entry == .removeFromRow ? theme.colors.danger : theme.colors.text
        return HStack(spacing: Space.s) {
            Text(menu.label(entry: entry)).textStyle(.body).lineLimit(2)
            Spacer(minLength: 0)
            IconImage(entry.icon, size: 19).foregroundStyle(entry == .removeFromRow ? theme.colors.danger : theme.colors.muted)
        }
        .foregroundStyle(color)
        .padding(.horizontal, Space.m)
        .padding(.vertical, Space.s)
        .contentShape(.rect)
    }
}

private extension ItemMenuEntry {
    var icon: ArclightIcon {
        switch self {
        case .play: .play
        case .markWatched, .markUnwatched: .checkCircle
        case .addToCollection: .plus
        case .addToFavorites, .removeFromFavorites: .heart
        case .showDetails: .info
        default: .eye
        }
    }
}

private struct CollectionPickerSheet: View {
    let picker: CollectionPicker
    let send: (ItemMenuAction) -> Void
    @State private var name = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                HStack {
                    Text("Add to collection").textStyle(.title)
                    Spacer()
                    CircleButton(icon: .x, label: "Close") { send(ItemMenuActionClosePicker.shared) }
                }
                if picker.isLoading {
                    ProgressView().frame(maxWidth: .infinity)
                } else if !picker.collections.isEmpty {
                    ListCard {
                        ForEach(Array(picker.collections.enumerated()), id: \.offset) { index, collection in
                            if index > 0 { ListDivider() }
                            Button { send(ItemMenuActionPickCollection(collection: collection)) } label: {
                                ListRow(title: collection.title, showsChevron: false, leading: { IconTile(icon: .layout) }, trailing: { EmptyView() })
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                ArclightTextField(label: "New collection", text: $name, placeholder: "Name")
                Button("Create and add") { send(ItemMenuActionCreateCollection(name: name)) }
                    .buttonStyle(ArclightButtonStyle())
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
            }
            .padding(Space.l)
        }
        .denScreen()
    }
}
