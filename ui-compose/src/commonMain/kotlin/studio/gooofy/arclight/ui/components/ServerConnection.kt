package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.features.sources.presentation.ServerAddressInput
import studio.gooofy.arclight.features.sources.presentation.ServerScheme
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun StepColumn(contentPadding: PaddingValues, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onClose)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth).padding(horizontal = ArclightSpace.xl),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.l),
    ) {
        CircleButton(ArclightIcons.X, "Close", onClose)
        content()
    }
}

@Composable
fun StepHeader(title: String, message: String) {
    Text(title, style = ArclightTheme.typography.title)
    Text(message, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
}

@Composable
fun ServerUserList(users: List<ServerUser>, chosen: ServerUser?, onChoose: (ServerUser) -> Unit, footer: (@Composable () -> Unit)? = null) {
    val colors = ArclightTheme.colors
    ListCard {
        users.forEachIndexed { index, user ->
            if (index > 0) ListDivider()
            ListRow(
                user.name,
                showsChevron = false,
                onClick = { onChoose(user) },
                leading = { ProfileFace(user.name.take(1).uppercase(), index, size = 36.dp) },
                trailing = {
                    if (user.id == chosen?.id) Icon(ArclightIcons.Check, contentDescription = "Chosen", tint = colors.accent, modifier = Modifier.size(18.dp))
                },
            )
        }
        footer?.let {
            if (users.isNotEmpty()) ListDivider()
            it()
        }
    }
}

@Composable
fun PasswordSignIn(user: ServerUser, password: String, isSigningIn: Boolean, onPasswordChange: (String) -> Unit, onSignIn: () -> Unit) {
    ArclightTextField(
        password,
        onPasswordChange,
        label = "${user.name}'s password",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        isSecret = true,
    )
    ArclightButton("Sign in", onSignIn, Modifier.fillMaxWidth(), enabled = password.isNotEmpty(), isLoading = isSigningIn)
}

@Composable
fun StepError(error: AppError?) {
    error?.let { Text(it.userMessage, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.accent) }
}

@Composable
fun ServerAddressFields(
    address: ServerAddressInput,
    onSchemeChange: (ServerScheme) -> Unit,
    onHostChange: (String) -> Unit,
    onPathChange: (String) -> Unit,
) {
    var picksScheme by remember { mutableStateOf(false) }
    ArclightTextField(
        value = address.host,
        onValueChange = onHostChange,
        label = "Server address",
        placeholder = "192.168.1.20:8096",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        prefix = FieldPrefix(address.scheme.label) { picksScheme = true },
    )
    ArclightTextField(
        value = address.path,
        onValueChange = onPathChange,
        label = "Path (optional)",
        placeholder = "/emby",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
    )
    if (picksScheme) {
        val schemes = ServerAddressInput.schemes
        PickerSheet(
            "Protocol",
            schemes.map { PickerOption(it.label, isSelected = it == address.scheme, subtitle = it.detail) },
            onDismiss = { picksScheme = false },
        ) { index ->
            onSchemeChange(schemes[index])
            picksScheme = false
        }
    }
}
