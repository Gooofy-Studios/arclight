package studio.gooofy.arclight.android

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.gooofy.arclight.ui.components.FloatingTabBar
import studio.gooofy.arclight.ui.components.TabItem
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace

enum class ShellTab { Home, Library, Search, Settings }

private val allTabs = listOf(
    TabItem(ShellTab.Home, "Home", ArclightIcons.Home),
    TabItem(ShellTab.Library, "Library", ArclightIcons.Lib),
    TabItem(ShellTab.Search, "Search", ArclightIcons.Search),
    TabItem(ShellTab.Settings, "Settings", ArclightIcons.Gear),
)

@Composable
fun BoxScope.ShellTabBar(selected: ShellTab, isWide: Boolean, showsSettings: Boolean, glitches: Boolean, onSelect: (ShellTab) -> Unit) {
    val tabs = if (showsSettings) allTabs else allTabs.filter { it.value != ShellTab.Settings }
    FloatingTabBar(
        tabs,
        selected,
        onSelect,
        Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime)).padding(bottom = ArclightSpace.s),
        showsAllLabels = isWide,
        glitches = glitches,
    )
}
