package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import studio.gooofy.arclight.ui.theme.ArclightSpace

enum class WindowTier { Phone, Small, Medium, Large }

data class WindowLayout(val width: Dp = 0.dp, val height: Dp = 0.dp) {
    val tier: WindowTier
        get() = when {
            width < SmallTabletMinWidth -> WindowTier.Phone
            width < MediumTabletMinWidth -> WindowTier.Small
            width < LargeTabletMinWidth -> WindowTier.Medium
            else -> WindowTier.Large
        }
    val isTablet: Boolean get() = tier != WindowTier.Phone
    val isLandscape: Boolean get() = width > height
    val inset: Dp get() = if (isTablet) TabletInset else ArclightSpace.xl
    val cardInset: Dp get() = if (isTablet) TabletInset else ArclightSpace.l
    val titleInset: Dp get() = inset - cardInset

    val contentWidth: Dp get() = width - inset * 2

    fun fitColumns(minWidth: Dp, spacing: Dp, available: Dp = contentWidth): Int =
        floor((available + spacing) / (minWidth + spacing)).toInt().coerceAtLeast(1)
}

val TabletInset = 40.dp
val TabletSheetWidth = 480.dp
val TabletGridSpacing = 20.dp
val TabletRowSpacing = 26.dp
private val SmallTabletMinWidth = 600.dp
private val MediumTabletMinWidth = 900.dp
private val LargeTabletMinWidth = 1200.dp

val LocalWindowLayout = compositionLocalOf { WindowLayout() }
val LocalShowsBackButton = staticCompositionLocalOf { true }
val LocalGoHome = compositionLocalOf<(() -> Unit)?> { null }
val LocalIsInSettingsPane = staticCompositionLocalOf { false }

@Composable
fun ProvideWindowLayout(content: @Composable () -> Unit) {
    BoxWithConstraints {
        CompositionLocalProvider(LocalWindowLayout provides WindowLayout(maxWidth, maxHeight), content = content)
    }
}
