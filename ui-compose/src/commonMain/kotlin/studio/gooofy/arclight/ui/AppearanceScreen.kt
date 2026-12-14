package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.domain.ThemeName
import studio.gooofy.arclight.features.settings.presentation.AppearanceAction
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.components.ArclightToggle
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightPalettes
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme
import studio.gooofy.arclight.ui.theme.of

private val themeDescriptions = mapOf(
    ThemeName.Charcoal to "Warm brown, brass",
    ThemeName.Storm to "Blue-grey, copper",
)

private val appearanceOptions = listOf(Appearance.Dark to "Dark", Appearance.Light to "Light", Appearance.System to "System")

@Composable
fun AppearanceScreen(viewModel: AppearanceViewModel, onBack: () -> Unit, contentPadding: PaddingValues) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        LargeTitle("Appearance", onBack = onBack)
        Column(Modifier.padding(horizontal = ArclightSpace.l)) {
            FieldLabel("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
                ThemeName.entries.forEach { theme ->
                    ThemeCard(theme, isSelected = theme == settings.theme, Modifier.weight(1f)) {
                        viewModel.onAction(AppearanceAction.SelectTheme(theme))
                    }
                }
            }
        }
        ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
            ListRow("Mode", showsChevron = false, trailing = {
                SegmentedControl(appearanceOptions, settings.appearance, { viewModel.onAction(AppearanceAction.SelectAppearance(it)) }, Modifier.width(220.dp))
            })
            ListDivider()
            ListRow("Show media badges", subtitle = "4K and Dolby Vision on posters", showsChevron = false, trailing = {
                ArclightToggle(settings.showsMediaBadges, { viewModel.onAction(AppearanceAction.ShowMediaBadges(it)) })
            })
        }
    }
}

@Composable
private fun ThemeCard(theme: ThemeName, isSelected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val colors = ArclightTheme.colors
    val preview = ArclightPalettes.of(theme, ArclightTheme.isDark)
    val shape = RoundedCornerShape(ArclightRadius.l)
    Column(
        modifier
            .clip(shape)
            .background(colors.surface)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.accent else colors.line, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(ArclightSpace.m),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxs),
    ) {
        ThemeSwatch(preview)
        Row(Modifier.fillMaxWidth().padding(top = ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
            Text(theme.name, style = ArclightTheme.typography.bodyStrong, modifier = Modifier.weight(1f))
            if (isSelected) Icon(ArclightIcons.CheckCircle, contentDescription = "Selected", tint = colors.accent, modifier = Modifier.size(20.dp))
        }
        Text(themeDescriptions.getValue(theme), style = ArclightTheme.typography.secondary, color = colors.muted)
    }
}

@Composable
private fun ThemeSwatch(preview: ArclightColors) {
    Column(
        Modifier.width(44.dp).height(88.dp).clip(RoundedCornerShape(ArclightSpace.s)).background(preview.bg).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(7.dp).background(preview.raised, RoundedCornerShape(4.dp)))
        Box(Modifier.width(18.dp).height(7.dp).background(preview.raised, RoundedCornerShape(4.dp)))
        Box(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(20.dp).background(preview.accent, RoundedCornerShape(6.dp)))
    }
}
