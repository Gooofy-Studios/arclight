import Shared
import SwiftUI

struct AddHomeRowView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.addHomeRowViewModel(), state: \.state) }) { store in
            AddHomeRowContent(store: store, onFinished: { dismiss() })
        }
        .denScreen()
    }
}

private struct AddHomeRowContent: View {
    let store: ViewModelStore<AddHomeRowViewModel, AddHomeRowState>
    let onFinished: () -> Void

    var body: some View {
        ScrollView {
            Group {
                if let draft = store.state.draft {
                    FilteredRowForm(draft: draft, send: send)
                } else {
                    RowChoices(state: store.state, send: send)
                }
            }
            .settingsColumn()
        }
        .backBar(onBack: back)
        .task {
            for await effect in store.viewModel.effects where effect is AddHomeRowEffectAdded {
                onFinished()
            }
        }
    }

    private func back() {
        if store.state.draft == nil { onFinished() } else { send(AddHomeRowActionCloseLibrary.shared) }
    }

    private func send(_ action: AddHomeRowAction) {
        store.viewModel.onAction(action: action)
    }
}

private struct RowChoices: View {
    let state: AddHomeRowState
    let send: (AddHomeRowAction) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xl) {
            LargeTitle(text: "Add a row").padding(.horizontal, Space.xl - Space.l)
            if state.isLoading {
                ProgressView().frame(maxWidth: .infinity)
            } else {
                choices("From a library", state.libraries.map { ($0.name, AddHomeRowActionChooseLibrary(library: $0) as AddHomeRowAction) })
                choices("From Trakt", state.lists.map { ($0.name, AddHomeRowActionAddList(list: $0) as AddHomeRowAction) })
                choices("Collections", state.collections.map { ($0.headline, AddHomeRowActionAddFolder(item: $0) as AddHomeRowAction) })
                choices("Playlists", state.playlists.map { ($0.headline, AddHomeRowActionAddFolder(item: $0) as AddHomeRowAction) })
            }
        }
    }

    @ViewBuilder private func choices(_ label: String, _ options: [(title: String, action: AddHomeRowAction)]) -> some View {
        if !options.isEmpty {
            VStack(alignment: .leading, spacing: Space.xs) {
                FieldLabel(text: label)
                ListCard {
                    ForEach(Array(options.enumerated()), id: \.offset) { index, option in
                        if index > 0 { ListDivider() }
                        Button { send(option.action) } label: {
                            ListRow(title: option.title, leading: { EmptyView() }, trailing: { EmptyView() })
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }
}

private struct FilteredRowForm: View {
    let draft: FilteredRowDraft
    let send: (AddHomeRowAction) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xl) {
            VStack(alignment: .leading, spacing: Space.xs) {
                LargeTitle(text: draft.library.name)
                Text("Pick what this row shows. New additions come first.").textStyle(.body).foregroundStyle(theme.colors.muted)
            }
            .padding(.horizontal, Space.xl - Space.l)
            FilterGroupsView(groups: draft.groups) { send(AddHomeRowActionToggleFilter(kind: $0, index: Int32($1))) }
            ListCard {
                ListRow(
                    title: draft.canAdd ? draft.title : "No filters yet",
                    subtitle: draft.canAdd ? "Row name" : "Choose at least one filter",
                    showsChevron: false,
                    leading: { IconTile(icon: .layout) },
                    trailing: { EmptyView() }
                )
            }
            Button("Add row") { send(AddHomeRowActionAddFiltered.shared) }
                .buttonStyle(ArclightButtonStyle())
                .disabled(!draft.canAdd)
        }
    }
}
