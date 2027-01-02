package studio.gooofy.arclight.android.tv.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.android.tv.TvPage
import studio.gooofy.arclight.android.tv.TvPressable
import studio.gooofy.arclight.android.tv.TvSpace
import studio.gooofy.arclight.android.tv.TvText
import studio.gooofy.arclight.android.tv.entersAt
import studio.gooofy.arclight.android.tv.rememberEntry
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.features.profiles.presentation.ProfilesState
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val MarkTop = 75.dp
private val TilesTop = 235.dp
private val FaceSize = 110.dp
private val TileGap = 42.dp

@Composable
fun TvProfilePicker(state: ProfilesState, onChoose: (ProfileTile) -> Unit, onAdd: () -> Unit) {
    val entry = rememberEntry()
    val startId = state.active?.id ?: state.tiles.firstOrNull()?.id
    TvPage(entry) {
        Column(Modifier.align(Alignment.TopCenter).padding(top = MarkTop), Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
            Wordmark(height = 42.dp)
            Text("Who's watching?", style = TvText.heading)
        }
        LazyRow(
            Modifier.align(Alignment.TopCenter).padding(top = TilesTop - TvSpace.ring),
            contentPadding = PaddingValues(horizontal = TvSpace.edge, vertical = TvSpace.ring),
            horizontalArrangement = Arrangement.spacedBy(TileGap),
        ) {
            items(state.tiles, key = { it.id }) { tile ->
                FaceTile(tile.name, tile.hasPin, { onChoose(tile) }, Modifier.entersAt(entry, tile.id == startId)) { ProfileFace(tile.initial, tile.avatar, size = FaceSize) }
            }
            if (state.canManage) item { FaceTile("Add", hasPin = false, onAdd, Modifier) { AddFace() } }
        }
    }
}

@Composable
private fun FaceTile(name: String, hasPin: Boolean, onClick: () -> Unit, modifier: Modifier, face: @Composable () -> Unit) {
    Column(Modifier.width(FaceSize), Arrangement.spacedBy(15.dp), Alignment.CenterHorizontally) {
        TvPressable(onClick, ArclightRadius.pill, modifier.size(FaceSize).semantics { contentDescription = name }, focusedContainer = Color.Transparent) { _ -> face() }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f, fill = false), style = TvText.key, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (hasPin) Icon(ArclightIcons.Lock, "Locked", Modifier.size(13.dp), tint = ArclightTheme.colors.muted)
        }
    }
}

@Composable
private fun AddFace() {
    Box(Modifier.fillMaxSize().background(ArclightTheme.colors.raised, CircleShape), contentAlignment = Alignment.Center) {
        Icon(ArclightIcons.Plus, contentDescription = null, Modifier.size(34.dp), tint = ArclightTheme.colors.muted)
    }
}
