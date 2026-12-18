package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

val SettingsMaxWidth = 640.dp

private val GroupTextInset = 6.dp
private val DangerRowHeight = 54.dp

data class TitleAction(val label: String, val onClick: () -> Unit)

@Composable
fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    isInline: Boolean = false,
    action: TitleAction? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackBarScreen(onBack, contentPadding, title.takeIf { isInline }, action, if (isInline) ArclightSpace.l else ArclightSpace.xl) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).widthIn(max = SettingsMaxWidth),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            if (!isInline) LargeTitle(title)
            Column(
                Modifier.padding(horizontal = ArclightSpace.l).padding(bottom = ArclightSpace.xxl),
                verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
                content = content,
            )
        }
    }
}

@Composable
fun SettingsGroup(header: String? = null, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        header?.let { SettingsGroupHeader(it) }
        ListCard(content = content)
        footer?.let { SettingsGroupFooter(it) }
    }
}

@Composable
fun SettingsGroupHeader(text: String) {
    Text(
        text,
        style = ArclightTheme.typography.secondary.copy(fontWeight = FontWeight.SemiBold),
        color = ArclightTheme.colors.muted,
        modifier = Modifier.padding(start = GroupTextInset),
    )
}

@Composable
fun SettingsGroupFooter(text: String) {
    Text(
        text,
        style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.Normal),
        color = ArclightTheme.colors.muted,
        modifier = Modifier.padding(horizontal = GroupTextInset),
    )
}

@Composable
fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, subtitle: String? = null, icon: ImageVector? = null) {
    ListRow(title, subtitle = subtitle, icon = icon, showsChevron = false, trailing = { ArclightToggle(checked, onCheckedChange) })
}

@Composable
fun DangerRow(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = DangerRowHeight).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.danger)
    }
}

@Composable
fun ServerLogo() {
    Box(
        Modifier.size(38.dp).background(EmbyGreen, RoundedCornerShape(ArclightSpace.s)),
        contentAlignment = Alignment.Center,
    ) {
        Text("E", style = ArclightTheme.typography.bodyStrong, color = Color.White)
    }
}

@Composable
fun StatusDot(isHealthy: Boolean) {
    Box(Modifier.size(8.dp).background(if (isHealthy) HealthyGreen else WarningAmber, CircleShape))
}

private val EmbyGreen = Color(0xFF52B54B)
private val HealthyGreen = Color(0xFF8FD19A)
private val WarningAmber = Color(0xFFE7B35C)
