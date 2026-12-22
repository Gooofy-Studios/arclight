import Shared
import SwiftUI

struct LinkAccountView: View {
    let link: LinkState
    let kind: SourceKind
    let onAction: (AddServerAction) -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                CircleButton(icon: .back, label: "Back") { onAction(AddServerActionBackToSources.shared) }
                VStack(spacing: 0) {
                    ServerLogo(kind: kind, size: 72)
                    if link.servers.isEmpty {
                        LinkCodeSteps(link: link, onRetry: { onAction(AddServerActionRetryLink.shared) })
                    } else {
                        LinkedServers(link: link, kind: kind) { onAction(AddServerActionChooseLinkedServer(server: $0)) }
                    }
                }
                .padding(.top, 10)
                .frame(maxWidth: .infinity)
            }
            .frame(maxWidth: 520)
            .padding(.horizontal, Space.xl + 2)
            .padding(.vertical, Space.xl)
            .frame(maxWidth: .infinity)
        }
    }
}

private struct LinkCodeSteps: View {
    let link: LinkState
    let onRetry: () -> Void

    var body: some View {
        LinkHeader(title: AddServerCopy.shared.LINK_TITLE, message: AddServerCopy.shared.LINK_MESSAGE)
        CodeBoxes(code: link.code)
        if let error = link.error {
            LinkErrorText(error: error)
            Button(AddServerCopy.shared.LINK_RETRY, action: onRetry)
                .buttonStyle(ArclightButtonStyle())
                .padding(.top, 34)
        } else {
            LinkProgress(text: link.isAdding ? AddServerCopy.shared.LINK_CONNECTING : AddServerCopy.shared.LINK_WAITING)
            LinkButtons(url: link.url, code: link.code)
                .disabled(link.isAdding)
                .padding(.top, 34)
        }
    }
}

private struct LinkHeader: View {
    let title: String
    let message: String
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 10) {
            Text(title).textStyle(.largeTitle)
            Text(message).textStyle(.body).foregroundStyle(theme.colors.muted)
        }
        .multilineTextAlignment(.center)
        .padding(.vertical, 26)
    }
}

private struct CodeBoxes: View {
    private static let length = 4
    private static let letter = TextToken(fontFamily: TextToken.largeTitle.fontFamily, weight: .regular, size: 36, lineHeight: 1)

    let code: String?
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 10) {
            ForEach(Array(letters.enumerated()), id: \.offset) { _, letter in
                Text(letter)
                    .textStyle(Self.letter)
                    .frame(width: 62, height: 76)
                    .background(theme.colors.surface, in: .rect(cornerRadius: 18))
                    .overlay(RoundedRectangle(cornerRadius: 18).stroke(theme.colors.line))
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(letters.joined(separator: " "))
    }

    private var letters: [String] {
        code.map { $0.map(String.init) } ?? Array(repeating: "", count: Self.length)
    }
}

private struct LinkProgress: View {
    let text: String
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 10) {
            ProgressView().controlSize(.small).tint(theme.colors.accent)
            Text(text).textStyle(.secondary).foregroundStyle(theme.colors.muted)
        }
        .padding(.top, 18)
    }
}

private struct LinkButtons: View {
    let url: String
    let code: String?
    @State private var copied: String?
    @Environment(\.openURL) private var openURL

    var body: some View {
        VStack(spacing: 10) {
            Button(AddServerCopy.shared.LINK_OPEN) { openURL(URL(string: url)!) }
                .buttonStyle(ArclightButtonStyle())
            Button(isCopied ? AddServerCopy.shared.LINK_COPIED : AddServerCopy.shared.LINK_COPY) {
                UIPasteboard.general.string = code
                copied = code
            }
            .buttonStyle(ArclightButtonStyle(kind: .secondary))
            .disabled(code == nil)
        }
    }

    private var isCopied: Bool { code != nil && copied == code }
}

private struct LinkedServers: View {
    let link: LinkState
    let kind: SourceKind
    let onChoose: (LinkedServer) -> Void

    var body: some View {
        LinkHeader(title: AddServerCopy.shared.LINK_SERVERS_TITLE, message: AddServerCopy.shared.LINK_SERVERS_MESSAGE)
        ListCard {
            ForEach(Array(link.servers.enumerated()), id: \.offset) { index, server in
                if index > 0 { ListDivider() }
                Button { onChoose(server) } label: {
                    ListRow(title: server.name, subtitle: server.summary, showsChevron: true, leading: { ServerLogo(kind: kind) }, trailing: { EmptyView() })
                }
                .buttonStyle(.plain)
            }
        }
        .disabled(link.isAdding)
        if let error = link.error { LinkErrorText(error: error) }
        if link.isAdding { LinkProgress(text: AddServerCopy.shared.LINK_CONNECTING) }
    }
}

private struct LinkErrorText: View {
    let error: AppError
    @Environment(\.theme) private var theme

    var body: some View {
        Text(error.userMessage)
            .textStyle(.secondary)
            .foregroundStyle(theme.colors.accent)
            .multilineTextAlignment(.center)
            .padding(.top, 18)
    }
}
