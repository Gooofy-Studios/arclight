package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val DialogShape = RoundedCornerShape(32.dp)
private val DialogMaxWidth = 420.dp
private val DialogButtonHeight = 52.dp
private const val ICON_TILE_ALPHA = 0.16f

@Composable
fun DenDialog(
    icon: ImageVector,
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    link: DialogLink? = null,
) {
    val colors = ArclightTheme.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 34.dp)
                .widthIn(max = DialogMaxWidth)
                .shadow(30.dp, DialogShape, spotColor = colors.shadow)
                .background(colors.surface, DialogShape)
                .padding(start = ArclightSpace.xl, end = ArclightSpace.xl, top = 26.dp, bottom = ArclightSpace.l),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(56.dp).background(colors.danger.copy(alpha = ICON_TILE_ALPHA), RoundedCornerShape(ArclightRadius.m)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = colors.danger, modifier = Modifier.size(28.dp))
            }
            Text(title, style = ArclightTheme.typography.section, textAlign = TextAlign.Center, modifier = Modifier.padding(top = ArclightSpace.m))
            Text(
                message,
                style = ArclightTheme.typography.body,
                color = colors.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp, bottom = ArclightSpace.l),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogButton(confirm, colors.danger, Color.White, onConfirm)
                link?.let { DialogButton(it.label, colors.raised, colors.text, it.onClick) }
                DialogButton("Cancel", colors.raised, colors.text, onDismiss)
            }
        }
    }
}

class DialogLink(val label: String, val onClick: () -> Unit)

@Composable
private fun DialogButton(text: String, container: Color, content: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(DialogButtonHeight)
            .clip(CircleShape)
            .background(container)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = ArclightTheme.typography.button, color = content)
    }
}
