package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.PersonState
import studio.gooofy.arclight.features.library.presentation.PersonViewModel
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.fadesUnderBackBar
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PortraitSize = 132.dp
private val PersonMaxWidth = 640.dp
private val HeaderClearance = 64.dp

@Composable
fun PersonScreen(
    viewModel: PersonViewModel,
    showsMediaBadges: Boolean,
    onOpenItem: (MediaItem) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        BlurredBackdrop((state as? PersonState.Ready)?.person?.imageUrl)
        Column(
            Modifier.fillMaxSize().fadesUnderBackBar(contentPadding.calculateTopPadding()).verticalScroll(rememberScrollState(), overscrollEffect = null).padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (val current = state) {
                PersonState.Loading -> Unit
                is PersonState.Failed -> Text(
                    current.error.userMessage,
                    style = ArclightTheme.typography.body,
                    color = ArclightTheme.colors.muted,
                    modifier = Modifier.padding(top = 160.dp),
                )
                is PersonState.Ready -> PersonDetails(current, showsMediaBadges, onOpenItem)
            }
        }
        CircleButton(
            ArclightIcons.ArrowBack,
            "Back",
            onBack,
            Modifier.padding(top = contentPadding.calculateTopPadding()).padding(horizontal = ArclightSpace.l),
        )
    }
}

@Composable
private fun PersonDetails(ready: PersonState.Ready, showsMediaBadges: Boolean, onOpenItem: (MediaItem) -> Unit) {
    Column(
        Modifier.widthIn(max = PersonMaxWidth).fillMaxWidth().padding(horizontal = ArclightSpace.l).padding(top = HeaderClearance, bottom = ArclightSpace.xxl),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
            Artwork(ready.person.imageUrl, ready.person.name, Modifier.size(PortraitSize), radius = PortraitSize / 2)
            Text(ready.person.name, style = ArclightTheme.typography.largeTitle, textAlign = TextAlign.Center)
            ready.facts.forEach {
                Text(it, style = ArclightTheme.typography.body, color = ArclightTheme.colors.text.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            }
        }
        ready.person.overview?.let { Overview(it) }
        if (ready.movies.isNotEmpty()) PosterRow("Movies", ready.movies, showsMediaBadges, onOpenItem)
        if (ready.shows.isNotEmpty()) PosterRow("Shows", ready.shows, showsMediaBadges, onOpenItem)
    }
}
