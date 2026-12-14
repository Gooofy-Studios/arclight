package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.features.library.presentation.HomeViewModel
import studio.gooofy.arclight.features.library.presentation.ServerSection
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val LIBRARY_RATIO = 16f / 9f
private val LibraryCardWidth = 260.dp
private val ArtShade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    greeting: String,
    onOpenLibrary: (Library) -> Unit,
    contentPadding: PaddingValues,
    showsWordmark: Boolean,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        if (showsWordmark) item { Wordmark(Modifier.padding(start = ArclightSpace.xl, top = ArclightSpace.xs)) }
        item { Greeting(greeting, state.servers.size) }
        items(state.servers, key = { it.sourceId.value }) { server -> ServerShelf(server, onOpenLibrary) }
    }
}

@Composable
private fun Greeting(greeting: String, serverCount: Int) {
    Column(Modifier.padding(start = ArclightSpace.xl, end = ArclightSpace.xl, top = ArclightSpace.l)) {
        Text(greeting, style = ArclightTheme.typography.largeTitle)
        if (serverCount > 0) {
            Text(
                if (serverCount == 1) "Your libraries are ready." else "Your libraries from $serverCount servers.",
                style = ArclightTheme.typography.body,
                color = ArclightTheme.colors.muted,
                modifier = Modifier.padding(top = 7.dp),
            )
        }
    }
}

@Composable
private fun ServerShelf(server: ServerSection, onOpenLibrary: (Library) -> Unit) {
    Column(Modifier.padding(top = ArclightSpace.xxl)) {
        SectionHeader(server.name)
        server.error?.let {
            Text(it.userMessage, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.accent, modifier = Modifier.padding(horizontal = ArclightSpace.xl, vertical = ArclightSpace.xs))
        }
        LazyRow(
            contentPadding = PaddingValues(start = ArclightSpace.l, end = ArclightSpace.l, top = ArclightSpace.s, bottom = ArclightSpace.xl),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        ) {
            items(server.libraries, key = { it.id.value }) { library -> LibraryCard(library) { onOpenLibrary(library) } }
        }
    }
}

@Composable
private fun LibraryCard(library: Library, onClick: () -> Unit) {
    Artwork(
        library.imageUrl,
        library.name,
        Modifier.width(LibraryCardWidth).aspectRatio(LIBRARY_RATIO),
        radius = ArclightRadius.l,
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize().background(ArtShade))
        Text(
            library.name,
            style = ArclightTheme.typography.bodyStrong,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(ArclightSpace.s),
        )
    }
}
