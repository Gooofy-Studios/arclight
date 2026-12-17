package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val GlowHeight = 520.dp

@Composable
fun DenBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val colors = ArclightTheme.colors
    Box(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .drawBehind {
                val glow = Brush.radialGradient(
                    listOf(colors.bgRaised, Color.Transparent),
                    center = Offset(size.width / 2, 0f),
                    radius = maxOf(size.width * 0.8f, GlowHeight.toPx()),
                )
                drawRect(glow)
            },
        content = content,
    )
}

@Composable
fun LargeTitle(
    text: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    onBack: (() -> Unit)? = null,
    inset: Dp = ArclightSpace.xl,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = inset)) {
        onBack?.let { CircleButton(ArclightIcons.ArrowBack, "Back", it, Modifier.padding(bottom = ArclightSpace.s)) }
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.Bottom) {
            Text(text, style = ArclightTheme.typography.largeTitle, modifier = Modifier.weight(1f, fill = false))
            detail?.let { Text(it, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted, modifier = Modifier.padding(bottom = 5.dp)) }
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = ArclightSpace.xl), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = ArclightTheme.typography.section, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun SeeAllLink(onClick: () -> Unit) {
    Text(
        "See all",
        style = ArclightTheme.typography.bodyStrong,
        color = ArclightTheme.colors.accent,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

fun PaddingValues.withHorizontal(horizontal: Dp): PaddingValues = PaddingValues(
    start = horizontal,
    end = horizontal,
    top = calculateTopPadding(),
    bottom = calculateBottomPadding(),
)
