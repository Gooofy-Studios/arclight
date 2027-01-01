package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.features.sources.presentation.AddServerAction
import studio.gooofy.arclight.features.sources.presentation.AddServerCopy
import studio.gooofy.arclight.features.sources.presentation.LinkState
import studio.gooofy.arclight.features.sources.presentation.summary
import studio.gooofy.arclight.ui.CodeBoxes
import studio.gooofy.arclight.ui.components.InlineDial
import studio.gooofy.arclight.ui.components.ServerLogo
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val LinkWidth = 420.dp

@Composable
fun TvLinkScreen(link: LinkState, kind: SourceKind, onAction: (AddServerAction) -> Unit) {
    val picksServer = link.servers.isNotEmpty()
    key(picksServer, link.error != null) {
        val entry = rememberEntry()
        TvPage(entry) {
            Column(Modifier.align(Alignment.Center).width(LinkWidth), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) {
                ServerLogo(kind, 56.dp)
                if (picksServer) LinkedServers(link, kind, entry, onAction) else LinkCode(link, entry, onAction)
                link.error?.let { Text(it.userMessage, style = TvText.overview, color = ArclightTheme.colors.accent, textAlign = TextAlign.Center) }
            }
        }
    }
}

@Composable
private fun LinkCode(link: LinkState, entry: FocusRequester, onAction: (AddServerAction) -> Unit) {
    LinkHeading(AddServerCopy.LINK_TITLE, AddServerCopy.LINK_MESSAGE)
    CodeBoxes(link.code)
    if (link.error == null) {
        Box(Modifier.entersAt(entry).focusable()) { Progress(if (link.isAdding) AddServerCopy.LINK_CONNECTING else AddServerCopy.LINK_WAITING) }
    } else {
        TvButton(AddServerCopy.LINK_RETRY, { onAction(AddServerAction.RetryLink) }, Modifier.entersAt(entry))
    }
}

@Composable
private fun LinkedServers(link: LinkState, kind: SourceKind, entry: FocusRequester, onAction: (AddServerAction) -> Unit) {
    LinkHeading(AddServerCopy.LINK_SERVERS_TITLE, AddServerCopy.LINK_SERVERS_MESSAGE)
    LazyColumn(contentPadding = PaddingValues(vertical = TvSpace.ring), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(link.servers) { index, server ->
            TvListRow(server.name, { if (!link.isAdding) onAction(AddServerAction.ChooseLinkedServer(server)) }, Modifier.fillMaxWidth().entersAt(entry, index == 0), server.summary) { ServerLogo(kind, 30.dp) }
        }
    }
    if (link.isAdding) Progress(AddServerCopy.LINK_CONNECTING)
}

@Composable
private fun LinkHeading(title: String, message: String) {
    Text(title, style = TvText.heading, textAlign = TextAlign.Center)
    Text(message, style = TvText.overview, color = ArclightTheme.colors.muted, textAlign = TextAlign.Center)
}

@Composable
private fun Progress(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        InlineDial()
        Text(text, style = TvText.detail, color = ArclightTheme.colors.muted)
    }
}
