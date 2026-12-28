package studio.gooofy.arclight.android.player

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.Chapter
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val CardWidth = 132.dp
private const val THUMBNAIL_RATIO = 16f / 9f

@Composable
fun ChapterStrip(chapters: List<Chapter>, currentIndex: Int, onSelect: (Chapter) -> Unit) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0))
    LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        itemsIndexed(chapters) { index, chapter ->
            ChapterCard(chapter, number = index + 1, isCurrent = index == currentIndex) { onSelect(chapter) }
        }
    }
}

@Composable
private fun ChapterCard(chapter: Chapter, number: Int, isCurrent: Boolean, onClick: () -> Unit) {
    val accent = ArclightTheme.colors.accent
    val shape = RoundedCornerShape(ArclightRadius.s)
    Column(Modifier.width(CardWidth).clickable(role = Role.Button, onClick = onClick), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Artwork(
            chapter.imageUrl,
            contentDescription = null,
            radius = ArclightRadius.s,
            labelsMissing = false,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(THUMBNAIL_RATIO)
                .border(2.dp, if (isCurrent) accent else Color.Transparent, shape),
        )
        Text(
            chapter.name ?: "Chapter $number",
            style = ArclightTheme.typography.caption,
            color = if (isCurrent) accent else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(playbackTimestamp(chapter.startSeconds), style = ArclightTheme.typography.caption, color = Color.White.copy(alpha = 0.6f))
    }
}
