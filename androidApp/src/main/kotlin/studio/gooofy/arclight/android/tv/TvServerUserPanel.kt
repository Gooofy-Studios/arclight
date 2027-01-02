package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.ServerUser

data class TvUserStep(
    val users: List<ServerUser>,
    val marked: ServerUser?,
    val chosen: ServerUser?,
    val isLoading: Boolean,
    val isSigningIn: Boolean,
    val error: AppError?,
)

@Composable
fun TvServerUserPanel(
    title: String,
    message: String,
    step: TvUserStep,
    onChoose: (ServerUser) -> Unit,
    onPassword: (String) -> Unit,
    onClose: () -> Unit,
    unlinkLabel: String? = null,
    onUnlink: () -> Unit = {},
) {
    val note = step.error?.userMessage ?: message
    val chosen = step.chosen?.takeIf { it.hasPassword }
    when {
        chosen != null -> TvTextPanel(chosen.name, if (chosen.usesPin) "Plex PIN" else "Password", "Sign in", onClose, step.error?.userMessage, isSecret = true, isLoading = step.isSigningIn, isComplete = { it.isNotEmpty() || !chosen.usesPin }, onDone = onPassword)
        step.isLoading || step.isSigningIn -> {
            val entry = rememberEntry()
            TvPanel(title, entry, onClose, note) { TvLoading(entry, Modifier.padding(top = 40.dp).fillMaxWidth()) }
        }
        else -> {
            val choices = step.users.map { TvChoice(it.name, "Needs a password".takeIf { _ -> it.hasPassword }, isSelected = it == step.marked) } + listOfNotNull(unlinkLabel?.let { TvChoice(it) })
            TvChoicePanel(title, choices.ifEmpty { listOf(TvChoice("Close")) }, onClose, note) { index ->
                val user = step.users.getOrNull(index)
                if (user != null) onChoose(user) else if (unlinkLabel != null) onUnlink() else onClose()
            }
        }
    }
}
