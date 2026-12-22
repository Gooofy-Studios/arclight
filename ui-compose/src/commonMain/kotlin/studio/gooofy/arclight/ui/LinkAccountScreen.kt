package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.LinkedServer
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerCopy
import studio.gooofy.arclight.features.sources.presentation.LinkState
import studio.gooofy.arclight.features.sources.presentation.summary
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.ServerLogo
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
internal fun LinkAccountScreen(link: LinkState, kind: SourceKind, onAction: (AddServerAction) -> Unit, onCopy: (String) -> Unit, contentPadding: PaddingValues) {
    FormColumn(contentPadding, 0.dp) {
        CircleButton(ArclightIcons.ArrowBack, "Back", { onAction(AddServerAction.BackToSources) })
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ServerLogo(kind, 72.dp)
            if (link.servers.isEmpty()) LinkCodeSteps(link, onAction, onCopy) else LinkedServers(link, kind, onAction)
        }
    }
}

@Composable
private fun LinkCodeSteps(link: LinkState, onAction: (AddServerAction) -> Unit, onCopy: (String) -> Unit) {
    LinkHeader(AddServerCopy.LINK_TITLE, AddServerCopy.LINK_MESSAGE)
    CodeBoxes(link.code)
    val error = link.error
    if (error == null) {
        LinkProgress(if (link.isAdding) AddServerCopy.LINK_CONNECTING else AddServerCopy.LINK_WAITING)
        LinkButtons(link, onCopy)
    } else {
        LinkError(error)
        ArclightButton(AddServerCopy.LINK_RETRY, { onAction(AddServerAction.RetryLink) }, Modifier.fillMaxWidth().padding(top = 34.dp))
    }
}

@Composable
private fun LinkHeader(title: String, message: String) {
    Text(title, Modifier.padding(top = 26.dp, bottom = 10.dp), style = ArclightTheme.typography.largeTitle, textAlign = TextAlign.Center)
    Text(message, Modifier.padding(bottom = 26.dp), style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center)
}

@Composable
private fun CodeBoxes(code: String?) {
    val shape = RoundedCornerShape(18.dp)
    val letters = code?.toList() ?: List(CODE_LENGTH) { null }
    Row(
        Modifier.clearAndSetSemantics { contentDescription = letters.filterNotNull().joinToString(" ") },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        letters.forEach { letter ->
            Box(
                Modifier.size(62.dp, 76.dp).background(ArclightTheme.colors.surface, shape).border(1.dp, ArclightTheme.colors.line, shape),
                contentAlignment = Alignment.Center,
            ) {
                letter?.let { Text(it.toString(), style = ArclightTheme.typography.largeTitle.copy(fontSize = 36.sp)) }
            }
        }
    }
}

@Composable
private fun LinkProgress(text: String) {
    Row(
        Modifier.padding(top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(14.dp), color = ArclightTheme.colors.accent, strokeWidth = 2.dp)
        Text(text, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted)
    }
}

@Composable
private fun LinkButtons(link: LinkState, onCopy: (String) -> Unit) {
    val uriHandler = LocalUriHandler.current
    var isCopied by remember(link.code) { mutableStateOf(false) }
    Column(Modifier.padding(top = 34.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ArclightButton(AddServerCopy.LINK_OPEN, { uriHandler.openUri(link.url) }, Modifier.fillMaxWidth(), enabled = !link.isAdding)
        ArclightButton(
            if (isCopied) AddServerCopy.LINK_COPIED else AddServerCopy.LINK_COPY,
            {
                link.code?.let(onCopy)
                isCopied = true
            },
            Modifier.fillMaxWidth(),
            style = ButtonStyle.Secondary,
            enabled = link.code != null && !link.isAdding,
        )
    }
}

@Composable
private fun LinkedServers(link: LinkState, kind: SourceKind, onAction: (AddServerAction) -> Unit) {
    LinkHeader(AddServerCopy.LINK_SERVERS_TITLE, AddServerCopy.LINK_SERVERS_MESSAGE)
    ListCard {
        link.servers.forEachIndexed { index, server ->
            if (index > 0) ListDivider()
            LinkedServerRow(server, kind) { if (!link.isAdding) onAction(AddServerAction.ChooseLinkedServer(server)) }
        }
    }
    link.error?.let { LinkError(it) }
    if (link.isAdding) LinkProgress(AddServerCopy.LINK_CONNECTING)
}

@Composable
private fun LinkedServerRow(server: LinkedServer, kind: SourceKind, onClick: () -> Unit) {
    ListRow(title = server.name, subtitle = server.summary, onClick = onClick, leading = { ServerLogo(kind) })
}

@Composable
private fun LinkError(error: AppError) {
    Text(
        error.userMessage,
        Modifier.padding(top = 18.dp),
        style = ArclightTheme.typography.secondary,
        color = ArclightTheme.colors.accent,
        textAlign = TextAlign.Center,
    )
}

private const val CODE_LENGTH = 4
