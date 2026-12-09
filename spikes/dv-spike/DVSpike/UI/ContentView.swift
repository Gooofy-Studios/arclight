import SwiftUI
import UniformTypeIdentifiers

struct ContentView: View {
    @State private var documents: [URL] = []
    @State private var selection: PlaybackSelection?
    @State private var isImporting = false
    @AppStorage("forceBaseLayer") private var forceBaseLayer = false

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Toggle("Force HDR10 base layer", isOn: $forceBaseLayer)
                    Button("Open from Files…") { isImporting = true }
                }
                Section("App Documents") {
                    ForEach(documents, id: \.self) { url in
                        Button(relativePath(url)) { play(url, scoped: false) }
                    }
                }
            }
            .navigationTitle("DV Spike")
            .onAppear(perform: loadDocuments)
            .onAppear(perform: autoplayFromLaunchArguments)
            .refreshable { loadDocuments() }
            .fileImporter(isPresented: $isImporting, allowedContentTypes: Self.mediaTypes) { result in
                if case .success(let url) = result { play(url, scoped: true) }
            }
            .fullScreenCover(item: $selection) { selection in
                PlayerScreen(selection: selection)
            }
        }
    }

    private static let mediaTypes: [UTType] = [.movie, .mpeg4Movie] + [UTType(filenameExtension: "mkv")].compactMap { $0 }

    private func play(_ url: URL, scoped: Bool) {
        selection = PlaybackSelection(url: url, isSecurityScoped: scoped, forceBaseLayer: forceBaseLayer, runsSeekTest: false)
    }

    private func autoplayFromLaunchArguments() {
        guard let name = UserDefaults.standard.string(forKey: "autoplay") else { return }
        selection = PlaybackSelection(url: URL.documentsDirectory.appending(path: name), isSecurityScoped: false,
                                      forceBaseLayer: UserDefaults.standard.bool(forKey: "forceBaseLayer"), runsSeekTest: true)
    }

    private func relativePath(_ url: URL) -> String {
        url.standardizedFileURL.path.replacingOccurrences(of: URL.documentsDirectory.standardizedFileURL.path + "/", with: "")
    }

    private func loadDocuments() {
        let files = FileManager.default.enumerator(at: URL.documentsDirectory, includingPropertiesForKeys: nil)?
            .compactMap { $0 as? URL } ?? []
        documents = files.filter { ["mkv", "mp4", "mov", "m4v"].contains($0.pathExtension.lowercased()) }
            .sorted { relativePath($0) < relativePath($1) }
    }
}

struct PlaybackSelection: Identifiable {
    let url: URL
    let isSecurityScoped: Bool
    let forceBaseLayer: Bool
    let runsSeekTest: Bool
    var id: URL { url }
}
