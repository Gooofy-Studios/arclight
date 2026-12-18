import Observation
import Shared
import SwiftUI

@Observable
final class ViewModelStore<VM: Lifecycle_viewmodelViewModel, UiState: AnyObject> {
    let viewModel: VM
    private(set) var state: UiState
    @ObservationIgnored private let owner: ViewModelOwner
    @ObservationIgnored private var observation: Task<Void, Never>?

    init(_ viewModel: VM, state: KeyPath<VM, SkieSwiftStateFlow<UiState>>) {
        let flow = viewModel[keyPath: state]
        self.viewModel = viewModel
        self.state = flow.value
        owner = ViewModelOwner(viewModel: viewModel)
        observation = Task { [weak self] in
            for await value in flow { self?.state = value }
        }
    }

    isolated deinit {
        observation?.cancel()
        owner.clear()
    }
}

struct WithViewModel<VM: Lifecycle_viewmodelViewModel, UiState: AnyObject, Content: View>: View {
    let make: () -> ViewModelStore<VM, UiState>
    @ViewBuilder let content: (ViewModelStore<VM, UiState>) -> Content
    @State private var store: ViewModelStore<VM, UiState>?

    var body: some View {
        if let store {
            content(store)
        } else {
            Color.clear
                .toolbar(.hidden, for: .navigationBar)
                .onAppear { store = make() }
        }
    }
}
