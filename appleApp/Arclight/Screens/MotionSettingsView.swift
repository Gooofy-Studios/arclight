import Shared
import SwiftUI

struct MotionSettingsView: View {
    let appearance: AppearanceStore

    var body: some View {
        SettingsPage(title: "Motion and effects") {
            SettingsGroup {
                ToggleRow(
                    title: "Tab switch glitch",
                    subtitle: "A quick glitch when you change tabs",
                    isOn: appearance.binding(\.glitchesTabSwitch) { AppearanceActionGlitchTabSwitch(glitches: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Row glitch",
                    subtitle: "Home rows tear in as they appear",
                    isOn: appearance.binding(\.glitchesRows) { AppearanceActionGlitchRows(glitches: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Details page glitch",
                    subtitle: "A quick glitch when a movie or show opens",
                    isOn: appearance.binding(\.glitchesTitles) { AppearanceActionGlitchTitles(glitches: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Zoom into titles",
                    subtitle: "A movie or show grows out of the poster you tap",
                    isOn: appearance.binding(\.zoomsIntoTitles) { AppearanceActionZoomIntoTitles(zooms: $0) }
                )
                ListDivider()
                ToggleRow(
                    title: "Blur backgrounds",
                    subtitle: "Softens the artwork behind movies and shows",
                    isOn: appearance.binding(\.blursBackdrops) { AppearanceActionBlurBackdrops(blurs: $0) }
                )
            }
            SettingsGroup {
                ToggleRow(
                    title: "Animated splash",
                    subtitle: "When off, Arclight opens on the still logo",
                    isOn: appearance.binding(\.showsSplash) { AppearanceActionShowSplash(shows: $0) }
                )
                if appearance.state.showsSplash {
                    ListDivider()
                    ToggleRow(
                        title: "Splash sound",
                        subtitle: "Plays with the splash, unless your phone is on silent",
                        isOn: appearance.binding(\.playsSplashSound) { AppearanceActionPlaySplashSound(plays: $0) }
                    )
                }
            }
        }
    }
}
