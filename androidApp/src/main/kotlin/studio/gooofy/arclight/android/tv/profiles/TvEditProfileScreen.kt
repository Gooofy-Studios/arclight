package studio.gooofy.arclight.android.tv.profiles

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.android.tv.TvButton
import studio.gooofy.arclight.android.tv.TvHeading
import studio.gooofy.arclight.android.tv.TvPage
import studio.gooofy.arclight.android.tv.TvPanel
import studio.gooofy.arclight.android.tv.TvPressable
import studio.gooofy.arclight.android.tv.TvServerUserPanel
import studio.gooofy.arclight.android.tv.TvSpace
import studio.gooofy.arclight.android.tv.TvTextPanel
import studio.gooofy.arclight.android.tv.TvUserStep
import studio.gooofy.arclight.android.tv.entersAt
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.android.tv.settings.ChoiceRow
import studio.gooofy.arclight.android.tv.settings.DangerRow
import studio.gooofy.arclight.android.tv.settings.SettingRow
import studio.gooofy.arclight.android.tv.settings.SettingsGroup
import studio.gooofy.arclight.android.tv.settings.SwitchRow
import studio.gooofy.arclight.features.profiles.presentation.EditProfileAction
import studio.gooofy.arclight.features.profiles.presentation.EditProfileState
import studio.gooofy.arclight.features.profiles.presentation.EditProfileViewModel
import studio.gooofy.arclight.features.profiles.presentation.LinkStep
import studio.gooofy.arclight.features.profiles.presentation.PinSetup
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val FacesWidth = 300.dp
private val FormStart = 440.dp
private const val FACES_PER_ROW = 4

@Composable
fun TvEditProfileScreen(viewModel: EditProfileViewModel, onFinished: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entry = rememberEntry()
    LaunchedEffect(viewModel) { viewModel.effects.collect { onFinished() } }
    TvPage(entry) {
        TvHeading(if (state.isNew) "Add profile" else "Edit profile", null, Modifier.padding(start = TvSpace.edge, top = TvSpace.top))
        Faces(state, viewModel::onAction, Modifier.padding(start = TvSpace.edge, top = 112.dp).width(FacesWidth))
        ProfileForm(
            state,
            entry,
            viewModel::onAction,
            Modifier.fillMaxSize().padding(start = FormStart, top = 62.dp, end = TvSpace.edge - TvSpace.ring),
        )
    }
    state.link?.let { LinkPanel(it, viewModel::onAction) }
    state.pinSetup?.let { PinPanel(it, viewModel::onAction) }
}

@Composable
private fun Faces(state: EditProfileState, onAction: (EditProfileAction) -> Unit, modifier: Modifier) {
    Column(modifier, Arrangement.spacedBy(28.dp), Alignment.CenterHorizontally) {
        ProfileFace(state.initial, state.avatar, size = 120.dp)
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            state.avatars.chunked(FACES_PER_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { index ->
                        val outline = if (index == state.avatar) Modifier.border(2.dp, ArclightTheme.colors.accent, CircleShape) else Modifier
                        TvPressable({ onAction(EditProfileAction.ChooseAvatar(index)) }, ArclightRadius.pill, Modifier.size(46.dp).semantics { contentDescription = "Color ${index + 1}" }, focusedContainer = Color.Transparent) { _ ->
                            Box(outline.size(46.dp).padding(4.dp)) { ProfileFace("", index, size = 38.dp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileForm(state: EditProfileState, entry: FocusRequester, onAction: (EditProfileAction) -> Unit, modifier: Modifier) {
    var editsName by remember { mutableStateOf(false) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = TvSpace.ring, vertical = TvSpace.ring), Arrangement.spacedBy(16.dp)) {
        SettingsGroup {
            SettingRow("Name", { editsName = true }, Modifier.entersAt(entry), value = state.name.ifBlank { "Choose a name" })
        }
        SettingsGroup("Signs in to", "Each profile keeps its own watch history on the server.") {
            state.servers.forEach { server -> SettingRow(server.name, { onAction(EditProfileAction.OpenServer(server.key)) }, value = server.user ?: "Not linked", icon = ArclightIcons.Server, opens = true) }
        }
        SettingsGroup("Restrictions") {
            SwitchRow("Kid profile", state.isKid, { onAction(EditProfileAction.SetKid(it)) }, "Simpler home screen, no settings")
            if (state.isKid) ChoiceRow("Allowed ratings", state.ratings, state.maxRating, { "Up to ${it.label}" }) { onAction(EditProfileAction.ChooseRating(it)) }
            SwitchRow("Require a PIN", state.requiresPin, { onAction(EditProfileAction.SetRequiresPin(it)) })
        }
        if (state.canDelete) SettingsGroup {
            DangerRow("Delete profile", "Delete ${state.name}?", "Its servers are signed out on this device and every other one.", "Delete profile") { onAction(EditProfileAction.Delete) }
        }
        TvButton("Save", { onAction(EditProfileAction.Save) }, Modifier.fillMaxWidth(), enabled = state.canSave, isLoading = state.isSaving)
    }
    if (editsName) {
        TvTextPanel("Name", "Name", "Done", { editsName = false }, initial = state.name, format = { it.replaceFirstChar(Char::uppercase) }) {
            onAction(EditProfileAction.NameChanged(it.trim()))
            editsName = false
        }
    }
}

@Composable
private fun LinkPanel(step: LinkStep, onAction: (EditProfileAction) -> Unit) {
    TvServerUserPanel(
        step.server.name,
        "Pick the server user this profile watches as.",
        TvUserStep(step.users, step.chosen, step.chosen, step.isLoading, step.isSigningIn, step.error),
        onChoose = { onAction(EditProfileAction.ChooseUser(it)) },
        onPassword = {
            onAction(EditProfileAction.PasswordChanged(it))
            onAction(EditProfileAction.SignIn)
        },
        onClose = { onAction(EditProfileAction.CloseLink) },
        unlinkLabel = "Don't use this server",
        onUnlink = { onAction(EditProfileAction.Unlink) },
    )
}

@Composable
private fun PinPanel(setup: PinSetup, onAction: (EditProfileAction) -> Unit) {
    val entry = rememberEntry()
    val message = when {
        setup.isMismatch -> "Those didn't match. Choose a PIN again."
        setup.isConfirming -> "Enter it once more to confirm."
        else -> "Choose a 4-digit PIN."
    }
    TvPanel("Require a PIN", entry, { onAction(EditProfileAction.ClosePin) }, message) {
        TvPinDots(setup.digits, Modifier.padding(vertical = 30.dp).align(Alignment.CenterHorizontally))
        TvPinPad({ onAction(EditProfileAction.PinDigit(it)) }, { onAction(EditProfileAction.PinDelete) }, entry, Modifier.align(Alignment.CenterHorizontally))
    }
}
