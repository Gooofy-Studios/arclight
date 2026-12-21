package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.features.settings.domain.Appearance
import studio.gooofy.arclight.features.settings.domain.ThemeName
import studio.gooofy.arclight.features.settings.presentation.AppearanceAction
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SegmentedControl
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.SettingsGroupFooter
import studio.gooofy.arclight.ui.components.SettingsGroupHeader
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.components.ToggleRow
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
    SettingsPage("Appearance", onBack, contentPadding) {
        Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            SettingsGroupHeader("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
                ThemeName.entries.forEach { theme ->
                    ThemeCard(theme, isSelected = theme == settings.theme, Modifier.weight(1f)) {
                        viewModel.onAction(AppearanceAction.SelectTheme(theme))
                    }
                }
            }
            SettingsGroupFooter("More themes are coming.")
        }
        SettingsGroup {
            ListRow("Mode", showsChevron = false, trailing = {
                SegmentedControl(
                    appearanceOptions,
                    settings.appearance,
                    { viewModel.onAction(AppearanceAction.SelectAppearance(it)) },
                    fillsWidth = false,
                    isCompact = true,
                )
            })
            ListDivider()
            ToggleRow(
                "Show media badges",
                settings.showsMediaBadges,
                { viewModel.onAction(AppearanceAction.ShowMediaBadges(it)) },
                subtitle = "4K and Dolby Vision on posters",
            )
            ListDivider()
            ToggleRow(
                "Blur backgrounds",
                settings.blursBackdrops,
                { viewModel.onAction(AppearanceAction.BlurBackdrops(it)) },
                subtitle = "Softens the artwork behind movies and shows",
            )
            ListDivider()
            ToggleRow(
                "Home carousel",
                settings.showsCarousel,
                { viewModel.onAction(AppearanceAction.ShowCarousel(it)) },
                subtitle = "Featured picks at the top of Home",
            )
            ListDivider()
            ToggleRow(
                "Tab switch glitch",
                settings.glitchesTabSwitch,
                { viewModel.onAction(AppearanceAction.GlitchTabSwitch(it)) },
                subtitle = "A quick flicker of static when you change tabs",
            )
            ListDivider()
            ToggleRow(
                "Zoom into titles",
                settings.zoomsIntoTitles,
                { viewModel.onAction(AppearanceAction.ZoomIntoTitles(it)) },
                subtitle = "A movie or show grows out of the poster you tap",
            )
            ListDivider()
            ToggleRow(
                "Animated splash",
                settings.showsSplash,
                { viewModel.onAction(AppearanceAction.ShowSplash(it)) },
                subtitle = "When off, Arclight opens on the still logo",
            )
            if (settings.showsSplash) {
                ListDivider()
                ToggleRow(
                    "Splash sound",
                    settings.playsSplashSound,
                    { viewModel.onAction(AppearanceAction.PlaySplashSound(it)) },
                    subtitle = "Plays with the splash, unless your phone is on silent",
                )
            }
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
            .padding(10.dp)
            .padding(bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        ThemeSwatch(preview)
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).padding(horizontal = ArclightSpace.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(theme.name, style = ArclightTheme.typography.bodyStrong, modifier = Modifier.weight(1f))
            if (isSelected) Icon(ArclightIcons.CheckCircle, contentDescription = "Selected", tint = colors.accent, modifier = Modifier.size(18.dp))
        }
        Text(
            themeDescriptions.getValue(theme),
            style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.Normal),
            color = colors.muted,
            modifier = Modifier.padding(horizontal = ArclightSpace.xxs),
        )
    }
}

@Composable
private fun ThemeSwatch(preview: ArclightColors) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(15.dp)).background(preview.bg)) {
        Box(Modifier.offset(10.dp, 12.dp).width(maxWidth * 0.6f).height(8.dp).background(preview.raised, RoundedCornerShape(4.dp)))
        Box(Modifier.offset(10.dp, 28.dp).width(maxWidth * 0.4f).height(8.dp).background(preview.raised.copy(alpha = 0.6f), RoundedCornerShape(4.dp)))
        Box(Modifier.offset(10.dp, maxHeight - 30.dp).width(60.dp).height(20.dp).background(preview.accent, CircleShape))
    }
}
