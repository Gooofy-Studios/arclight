package studio.gooofy.arclight.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.presentation.InfoSection
import studio.gooofy.arclight.features.playback.presentation.InfoTab
import studio.gooofy.arclight.features.playback.presentation.MediaInfo
import studio.gooofy.arclight.features.playback.presentation.MediaInfoState
import studio.gooofy.arclight.features.playback.presentation.MediaInfoViewModel
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.SettingsMaxWidth
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun MediaInfoScreen(viewModel: MediaInfoViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackBarScreen(onBack, contentPadding) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).widthIn(max = SettingsMaxWidth),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            LargeTitle("Media info")
            Column(Modifier.padding(horizontal = ArclightSpace.l), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
                when (val current = state) {
                    MediaInfoState.Loading -> Unit
                    is MediaInfoState.Failed -> Text(current.error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
                    is MediaInfoState.Ready -> MediaInfoContent(current.info)
                }
            }
        }
    }
}

@Composable
private fun MediaInfoContent(info: MediaInfo) {
    InfoGroup("On this device") {
        Column(Modifier.fillMaxWidth().padding(horizontal = ArclightSpace.l, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            Text(info.headline, style = ArclightTheme.typography.bodyStrong)
            info.reasons.forEach { Text(it, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted) }
        }
    }
    InfoSectionCard(info.file)
    if (info.tabs.isNotEmpty()) TrackTabs(info.tabs)
}

@Composable
private fun TrackTabs(tabs: List<InfoTab>) {
    var selection by remember(tabs) { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
        SegmentedControl(tabs.indices.map { it to tabs[it].title }, selection, onSelect = { selection = it })
        AnimatedContent(selection.coerceAtMost(tabs.lastIndex), transitionSpec = { fadeIn() togetherWith fadeOut() }) { index ->
            Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
                tabs[index].tracks.forEach { InfoSectionCard(it) }
            }
        }
    }
}

@Composable
private fun InfoSectionCard(section: InfoSection) {
    InfoGroup(section.title) {
        section.rows.forEachIndexed { index, row ->
            if (index > 0) ListDivider()
            ListRow(row.label, value = row.value, showsChevron = false)
        }
    }
}

@Composable
private fun InfoGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        FieldLabel(title)
        ListCard { content() }
    }
}
