package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import studio.gooofy.arclight.ui.theme.ArclightIcons
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun ArclightTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    isSecret: Boolean = false,
    prefix: FieldPrefix? = null,
    visualTransformation: VisualTransformation = if (isSecret) PasswordVisualTransformation() else VisualTransformation.None,
) {
    val colors = ArclightTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    Column(modifier.fillMaxWidth()) {
        FieldLabel(label)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = ArclightTheme.typography.body.copy(color = colors.text),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            interactionSource = interaction,
            decorationBox = { field ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ArclightControl.field)
                        .background(colors.surface, CircleShape)
                        .border(if (isFocused) 2.dp else 1.dp, if (isFocused) colors.accent else colors.line, CircleShape)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
                        prefix?.let { PrefixButton(it) }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty() && placeholder != null) {
                                Text(placeholder, style = ArclightTheme.typography.body, color = colors.muted)
                            }
                            field()
                        }
                    }
                }
            },
        )
    }
}

data class FieldPrefix(val label: String, val onClick: () -> Unit)

@Composable
private fun PrefixButton(prefix: FieldPrefix) {
    val colors = ArclightTheme.colors
    Row(
        Modifier.clickable(role = Role.Button, onClick = prefix.onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xxs),
    ) {
        Text(prefix.label, style = ArclightTheme.typography.bodyStrong, color = colors.accent)
        Icon(ArclightIcons.Down, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
    }
    Box(Modifier.width(1.dp).height(22.dp).background(colors.line))
}

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = ArclightTheme.typography.bodyStrong,
        color = ArclightTheme.colors.muted,
        modifier = modifier.padding(start = ArclightSpace.xxs, bottom = ArclightSpace.xs),
    )
}
