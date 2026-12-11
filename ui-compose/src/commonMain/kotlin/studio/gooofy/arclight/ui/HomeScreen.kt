package studio.gooofy.arclight.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.features.library.presentation.HomeAction
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection

@Composable
fun HomeScreen(viewModel: HomeViewModel, onOpenLibrary: (Library) -> Unit, onAddServer: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn {
        state.servers.forEach { server ->
            item(key = server.sourceId.value) { ServerHeader(server) { viewModel.onAction(HomeAction.RemoveServer(server.sourceId)) } }
            items(server.libraries, key = { it.id.value }) { library ->
                ListItem(headlineContent = { Text(library.name) }, modifier = Modifier.clickable { onOpenLibrary(library) })
            }
        }
        item { TextButton(onClick = onAddServer, modifier = Modifier.padding(16.dp)) { Text("Add server") } }
    }
}

@Composable
private fun ServerHeader(server: ServerSection, onRemove: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(server.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, contentDescription = "Remove server") }
        }
        server.error?.let { Text(it.userMessage, color = MaterialTheme.colorScheme.error) }
    }
}
