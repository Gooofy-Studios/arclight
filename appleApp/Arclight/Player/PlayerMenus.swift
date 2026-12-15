import Shared
import SwiftUI

extension PickerMenu where Value == Int? {
    static func subtitles(
        tracks: [SubtitleTrack],
        selected: Int?,
        sync: SyncControl,
        onSelect: @escaping (Int?) -> Void,
        onOpenChange: @escaping (Bool) -> Void
    ) -> Self {
        let off = MenuOption<Int?>(value: nil, label: "Off")
        let options = tracks.map { MenuOption<Int?>(value: Int($0.streamIndex), label: $0.label) }
        return PickerMenu(
            title: "Subtitles",
            icon: .cc,
            isActive: selected != nil,
            options: [off] + options,
            selection: selected,
            sync: sync,
            onSelect: onSelect,
            onOpenChange: onOpenChange
        )
    }

    static func audio(
        tracks: [AudioTrack],
        selected: Int?,
        convertsAudio: Bool,
        sync: SyncControl?,
        onSelect: @escaping (Int) -> Void,
        onOpenChange: @escaping (Bool) -> Void
    ) -> Self {
        let options = tracks.map { track in
            let isEnabled = track.isPlayable || convertsAudio
            return MenuOption<Int?>(
                value: Int(track.streamIndex),
                label: isEnabled ? track.label : "\(track.label) (not supported)",
                isEnabled: isEnabled
            )
        }
        return PickerMenu(
            title: "Audio",
            icon: .audio,
            options: options,
            selection: selected,
            sync: sync,
            onSelect: { $0.map(onSelect) },
            onOpenChange: onOpenChange
        )
    }
}

extension PickerMenu where Value == VersionOption {
    static func version(
        options: [VersionOption],
        selected: VersionOption,
        onSelect: @escaping (VersionOption) -> Void,
        onOpenChange: @escaping (Bool) -> Void
    ) -> Self {
        PickerMenu(
            title: "Version",
            icon: .film,
            options: options.map { MenuOption(value: $0, label: $0.label) },
            selection: selected,
            onSelect: onSelect,
            onOpenChange: onOpenChange
        )
    }
}

extension PickerMenu where Value == QualityOption {
    static func quality(
        options: [QualityOption],
        selected: QualityOption,
        onSelect: @escaping (QualityOption) -> Void,
        onOpenChange: @escaping (Bool) -> Void
    ) -> Self {
        PickerMenu(
            title: "Quality",
            icon: .hq,
            options: options.map { MenuOption(value: $0, label: $0.label) },
            selection: selected,
            onSelect: onSelect,
            onOpenChange: onOpenChange
        )
    }
}
