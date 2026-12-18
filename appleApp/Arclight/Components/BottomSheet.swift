import SwiftUI

private let sheetAnimation = Animation.smooth(duration: 0.3)
private let dismissDistance: CGFloat = 120

extension View {
    func bottomSheet<Item: Equatable, Sheet: View>(
        item: Item?,
        onDismiss: @escaping () -> Void,
        didDismiss: (() -> Void)? = nil,
        @ViewBuilder content: @escaping (Item) -> Sheet
    ) -> some View {
        modifier(BottomSheetPresenter(item: item, onDismiss: onDismiss, didDismiss: didDismiss, sheet: content))
    }

    func bottomSheet<Sheet: View>(isPresented: Binding<Bool>, @ViewBuilder content: @escaping () -> Sheet) -> some View {
        bottomSheet(item: isPresented.wrappedValue ? true : nil, onDismiss: { isPresented.wrappedValue = false }) { _ in content() }
    }
}

private struct BottomSheetPresenter<Item: Equatable, Sheet: View>: ViewModifier {
    let item: Item?
    let onDismiss: () -> Void
    let didDismiss: (() -> Void)?
    @ViewBuilder let sheet: (Item) -> Sheet
    @State private var shown: Item?
    @State private var isCovering = false
    @State private var isRaised = false

    func body(content: Content) -> some View {
        content
            .fullScreenCover(isPresented: $isCovering, onDismiss: didDismiss) {
                BottomSheetContainer(item: $shown, isRaised: $isRaised, onDismiss: onDismiss, content: sheet)
                    .presentationBackground(.clear)
            }
            .onChange(of: item, initial: true) { _, item in
                if let item { present(item) } else { lower() }
            }
    }

    private func present(_ item: Item) {
        shown = item
        guard !isCovering else { return withAnimation(sheetAnimation) { isRaised = true } }
        isRaised = true
        withoutAnimation { isCovering = true }
    }

    private func lower() {
        guard isCovering else { return }
        withAnimation(sheetAnimation) { isRaised = false } completion: {
            if !isRaised { withoutAnimation { isCovering = false } }
        }
    }

    private func withoutAnimation(_ change: () -> Void) {
        var transaction = Transaction()
        transaction.disablesAnimations = true
        withTransaction(transaction, change)
    }
}

private struct BottomSheetContainer<Item, Content: View>: View {
    @Binding var item: Item?
    @Binding var isRaised: Bool
    let onDismiss: () -> Void
    @ViewBuilder let content: (Item) -> Content
    @State private var hasAppeared = false
    @State private var dragOffset: CGFloat = 0
    @Environment(\.theme) private var theme

    private var isShown: Bool { isRaised && hasAppeared }

    var body: some View {
        ZStack(alignment: .bottom) {
            Color.black.opacity(isShown ? 0.55 : 0)
                .ignoresSafeArea()
                .onTapGesture(perform: onDismiss)
            if isShown {
                sheet
                    .padding(.top, Space.xxl)
                    .transition(.move(edge: .bottom))
            }
        }
        .onAppear { withAnimation(sheetAnimation) { hasAppeared = true } }
    }

    private var sheet: some View {
        VStack(spacing: 0) {
            Capsule()
                .fill(theme.colors.muted.opacity(0.45))
                .frame(width: 40, height: 5)
                .padding(.top, 10)
            if let item { content(item) }
        }
        .frame(maxWidth: .infinity)
        .background {
            DenBackground()
                .clipShape(UnevenRoundedRectangle(topLeadingRadius: Radius.xl, topTrailingRadius: Radius.xl))
                .ignoresSafeArea(edges: .bottom)
        }
        .offset(y: dragOffset)
        .gesture(dragToDismiss)
    }

    private var dragToDismiss: some Gesture {
        DragGesture()
            .onChanged { dragOffset = max($0.translation.height, 0) }
            .onEnded { drag in
                if drag.predictedEndTranslation.height > dismissDistance { return onDismiss() }
                withAnimation(sheetAnimation) { dragOffset = 0 }
            }
    }
}

struct FittingScrollView<Content: View>: View {
    @ViewBuilder let content: () -> Content
    @State private var height: CGFloat = 0

    var body: some View {
        ScrollView {
            content().onGeometryChange(for: CGFloat.self, of: \.size.height) { height = $0 }
        }
        .scrollBounceBehavior(.basedOnSize)
        .frame(maxHeight: height)
    }
}
