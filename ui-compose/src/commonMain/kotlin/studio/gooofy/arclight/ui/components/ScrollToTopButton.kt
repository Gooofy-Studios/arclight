package studio.gooofy.arclight.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons

@Composable
fun ScrollToTopButton(isVisible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(isVisible, modifier, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
        CircleButton(ArclightIcons.ArrowBack, "Back to top", onClick, Modifier.rotate(90f), size = 40.dp)
    }
}
