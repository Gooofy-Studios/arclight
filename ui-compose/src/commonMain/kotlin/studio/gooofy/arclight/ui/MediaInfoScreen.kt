package studio.gooofy.arclight.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.playback.presentation.InfoSection
import studio.gooofy.arclight.features.playback.presentation.MediaInfo
import studio.gooofy.arclight.features.playback.presentation.MediaInfoState
import studio.gooofy.arclight.features.playback.presentation.MediaInfoViewModel
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun MediaInfoScreen(viewModel: MediaInfoViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle("Media info", onBack = onBack)
        Column(Modifier.padding(horizontal = ArclightSpace.l), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
            when (val current = state) {
                MediaInfoState.Loading -> Unit
                is MediaInfoState.Failed -> Text(current.error.userMessage, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
                is MediaInfoState.Ready -> MediaInfoContent(current.info)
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
    info.sections.forEach { InfoSectionCard(it) }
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
