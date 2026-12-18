package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.FavoritesSection
import studio.gooofy.arclight.features.library.presentation.FavoritesState
import studio.gooofy.arclight.features.library.presentation.FavoritesViewModel
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.EmptyState
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.SectionHeader
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackBarScreen(onBack, contentPadding) { padding ->
        LazyColumn(contentPadding = padding, verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl)) {
            item { LargeTitle("Favorites") }
            favorites(state, showsMediaBadges, onOpenItem)
        }
    }
}

private fun LazyListScope.favorites(state: FavoritesState, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit) {
    val error = state.error
    when {
        state.isLoading -> item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ArclightTheme.colors.accent) }
        }
        error != null -> item {
            Text(error.userMessage, Modifier.padding(horizontal = ArclightSpace.xl), style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted)
        }
        state.isEmpty -> item { EmptyState(ArclightIcons.Heart, state.emptyTitle, state.emptyMessage) }
        else -> items(state.sections, key = FavoritesSection::title) { section ->
            Column {
                SectionHeader(section.title)
                PosterStrip(section.items, showsMediaBadges, onOpenItem)
            }
        }
    }
}
