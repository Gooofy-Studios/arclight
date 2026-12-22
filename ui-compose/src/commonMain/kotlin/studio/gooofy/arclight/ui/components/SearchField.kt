package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val FIELD_EDGE_ALPHA = 0.27f
private const val FIELD_GLOW_ALPHA = 0.13f

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ArclightTheme.colors
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().takesSearchFocus(),
        singleLine = true,
        textStyle = ArclightTheme.typography.body.copy(color = colors.text),
        cursorBrush = SolidColor(colors.accentBright),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            onSubmit()
            focusManager.clearFocus()
        }),
        decorationBox = { field ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(ArclightControl.field)
                    .shadow(18.dp, CircleShape, ambientColor = colors.accent, spotColor = colors.accent.copy(alpha = FIELD_GLOW_ALPHA))
                    .background(colors.surface, CircleShape)
                    .border(1.dp, colors.accentBright.copy(alpha = FIELD_EDGE_ALPHA), CircleShape)
                    .padding(start = 20.dp, end = ArclightSpace.l),
                horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(ArclightIcons.Search, contentDescription = null, tint = colors.muted, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = ArclightTheme.typography.body, color = colors.muted)
                    field()
                }
                if (value.isNotEmpty()) {
                    Text(
                        "Cancel",
                        style = ArclightTheme.typography.bodyStrong,
                        color = colors.accent,
                        modifier = Modifier.clickable(role = Role.Button) {
                            onCancel()
                            focusManager.clearFocus()
                        },
                    )
                }
            }
        },
    )
}

@Composable
fun <T> FilterChips(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        options.forEach { (value, label) ->
            FilterChipLabel(label, isSelected = value == selected, role = Role.Tab) { onSelect(value) }
        }
    }
}

@Composable
fun FilterChipLabel(
    text: String,
    isSelected: Boolean,
    icon: ImageVector? = null,
    showsChevron: Boolean = false,
    role: Role = Role.Button,
    onClick: () -> Unit,
) {
    val colors = ArclightTheme.colors
    val tint = if (isSelected) colors.onAccent else colors.muted
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (isSelected) colors.accent else colors.surface)
            .border(1.dp, if (isSelected) colors.accent else colors.line, CircleShape)
            .clickable(role = role, onClick = onClick)
            .padding(horizontal = ArclightSpace.l, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp)) }
        Text(text, style = ArclightTheme.typography.bodyStrong, color = tint, maxLines = 1)
        if (showsChevron) Icon(ArclightIcons.Down, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    }
}
