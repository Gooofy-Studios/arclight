package studio.gooofy.arclight.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.ContentRating
import studio.gooofy.arclight.features.profiles.presentation.EditProfileAction
import studio.gooofy.arclight.features.profiles.presentation.EditProfileState
import studio.gooofy.arclight.features.profiles.presentation.EditProfileViewModel
import studio.gooofy.arclight.features.profiles.presentation.LinkStep
import studio.gooofy.arclight.features.profiles.presentation.PinSetup
import studio.gooofy.arclight.ui.components.SettingsMaxWidth
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.ArclightToggle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.FieldLabel
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.PinPad
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun EditProfileScreen(viewModel: EditProfileViewModel, onFinished: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.effects.collect { onFinished() } }
    val link = state.link
    val pinSetup = state.pinSetup
    when {
        link != null -> StepColumn(contentPadding, onClose = { viewModel.onAction(EditProfileAction.CloseLink) }) {
            LinkServerStep(link, viewModel::onAction)
        }
        pinSetup != null -> StepColumn(contentPadding, onClose = { viewModel.onAction(EditProfileAction.ClosePin) }) {
            PinSetupStep(pinSetup, viewModel::onAction)
        }
        else -> EditProfileForm(state, viewModel::onAction, onBack = onFinished, contentPadding)
    }
}

@Composable
private fun EditProfileForm(state: EditProfileState, onAction: (EditProfileAction) -> Unit, onBack: () -> Unit, contentPadding: PaddingValues) {
    var confirmsDelete by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth).padding(horizontal = ArclightSpace.l),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        Header(state, onAction, onBack)
        Faces(state, onAction)
        ArclightTextField(state.name, { onAction(EditProfileAction.NameChanged(it)) }, label = "Name")
        Servers(state, onAction)
        Restrictions(state, onAction)
        if (state.canDelete) {
            ListCard {
                Text(
                    "Delete profile",
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { confirmsDelete = true }.padding(vertical = 14.dp),
                    style = ArclightTheme.typography.bodyStrong,
                    color = ArclightTheme.colors.danger,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    if (confirmsDelete) {
        AlertDialog(
            onDismissRequest = { confirmsDelete = false },
            title = { Text("Delete ${state.name}?") },
            text = { Text("Its servers are signed out on this device and every other one.") },
            confirmButton = {
                TextButton(onClick = { confirmsDelete = false; onAction(EditProfileAction.Delete) }) { Text("Delete profile") }
            },
        )
    }
}

@Composable
private fun Header(state: EditProfileState, onAction: (EditProfileAction) -> Unit, onBack: () -> Unit) {
    val colors = ArclightTheme.colors
    Box(Modifier.fillMaxWidth()) {
        CircleButton(ArclightIcons.ArrowBack, "Back", onBack, Modifier.align(Alignment.CenterStart))
        Text(if (state.isNew) "Add profile" else "Edit profile", Modifier.align(Alignment.Center), style = ArclightTheme.typography.section)
        Text(
            "Save",
            Modifier.align(Alignment.CenterEnd)
                .clickable(enabled = state.canSave, role = Role.Button) { onAction(EditProfileAction.Save) }
                .padding(ArclightSpace.xs),
            style = ArclightTheme.typography.bodyStrong,
            color = if (state.canSave) colors.accent else colors.muted,
        )
    }
}

@Composable
private fun Faces(state: EditProfileState, onAction: (EditProfileAction) -> Unit) {
    val colors = ArclightTheme.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
        ProfileFace(state.initial, state.avatar, size = 104.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
            state.avatars.forEach { index ->
                Box(
                    Modifier
                        .border(2.dp, if (index == state.avatar) colors.accent else Color.Transparent, CircleShape)
                        .padding(3.dp)
                        .clickable(role = Role.Button) { onAction(EditProfileAction.ChooseAvatar(index)) },
                ) {
                    ProfileFace("", index, size = 40.dp)
                }
            }
        }
    }
}

@Composable
private fun Servers(state: EditProfileState, onAction: (EditProfileAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        FieldLabel("Signs in to")
        ListCard {
            state.servers.forEachIndexed { index, server ->
                if (index > 0) ListDivider()
                ListRow(server.name, icon = ArclightIcons.Server, value = server.user ?: "Not linked", onClick = { onAction(EditProfileAction.OpenServer(server.key)) })
            }
        }
        Text(
            "Each profile keeps its own watch history on the server.",
            Modifier.padding(horizontal = ArclightSpace.l),
            style = ArclightTheme.typography.secondary,
            color = ArclightTheme.colors.muted,
        )
    }
}

@Composable
private fun Restrictions(state: EditProfileState, onAction: (EditProfileAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        FieldLabel("Restrictions")
        ListCard {
            ListRow("Kid profile", subtitle = "Simpler home screen, no settings", showsChevron = false, trailing = {
                ArclightToggle(state.isKid, { onAction(EditProfileAction.SetKid(it)) })
            })
            if (state.isKid) {
                ListDivider()
                OptionMenu(
                    state.ratings.map { MenuOption(it, it.limitLabel) },
                    state.maxRating,
                    { onAction(EditProfileAction.ChooseRating(it)) },
                ) { open ->
                    ListRow("Allowed ratings", value = state.maxRating.limitLabel, onClick = open)
                }
            }
            ListDivider()
            ListRow("Require a PIN", showsChevron = false, trailing = {
                ArclightToggle(state.requiresPin, { onAction(EditProfileAction.SetRequiresPin(it)) })
            })
        }
    }
}

@Composable
private fun StepColumn(contentPadding: PaddingValues, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth).padding(horizontal = ArclightSpace.xl),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.l),
    ) {
        CircleButton(ArclightIcons.X, "Close", onClose)
        content()
    }
}

@Composable
private fun ColumnScope.LinkServerStep(step: LinkStep, onAction: (EditProfileAction) -> Unit) {
    val colors = ArclightTheme.colors
    Text(step.server.name, style = ArclightTheme.typography.title)
    Text("Pick the server user this profile watches as.", style = ArclightTheme.typography.body, color = colors.muted)
    if (step.isLoading) {
        CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = colors.accent)
    } else {
        ListCard {
            step.users.forEachIndexed { index, user ->
                if (index > 0) ListDivider()
                ListRow(
                    user.name,
                    showsChevron = false,
                    onClick = { onAction(EditProfileAction.ChooseUser(user)) },
                    leading = { ProfileFace(user.name.take(1).uppercase(), index, size = 36.dp) },
                    trailing = {
                        if (user.id == step.chosen?.id) Icon(ArclightIcons.Check, contentDescription = "Chosen", tint = colors.accent, modifier = Modifier.size(18.dp))
                    },
                )
            }
            if (step.users.isNotEmpty()) ListDivider()
            ListRow(
                "Don't use this server",
                subtitle = "Its libraries are hidden for this profile",
                showsChevron = false,
                onClick = { onAction(EditProfileAction.Unlink) },
            )
        }
    }
    val chosen = step.chosen
    if (chosen != null && chosen.hasPassword) {
        ArclightTextField(
            step.password,
            { onAction(EditProfileAction.PasswordChanged(it)) },
            label = "${chosen.name}'s password",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isSecret = true,
        )
        ArclightButton(
            "Sign in",
            { onAction(EditProfileAction.SignIn) },
            Modifier.fillMaxWidth(),
            enabled = step.password.isNotEmpty(),
            isLoading = step.isSigningIn,
        )
    }
    step.error?.let { Text(it.userMessage, style = ArclightTheme.typography.secondary, color = colors.accent) }
}

@Composable
private fun ColumnScope.PinSetupStep(setup: PinSetup, onAction: (EditProfileAction) -> Unit) {
    val message = when {
        setup.isMismatch -> "Those didn't match. Choose a PIN again."
        setup.isConfirming -> "Enter it once more to confirm."
        else -> "Choose a 4-digit PIN."
    }
    Text(message, Modifier.fillMaxWidth(), style = ArclightTheme.typography.section, textAlign = TextAlign.Center)
    PinPad(
        setup.digits,
        onDigit = { onAction(EditProfileAction.PinDigit(it)) },
        onDelete = { onAction(EditProfileAction.PinDelete) },
        modifier = Modifier.align(Alignment.CenterHorizontally),
    )
}

private val ContentRating.limitLabel: String
    get() = "Up to $label"
