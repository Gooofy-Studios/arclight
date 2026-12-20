package studio.gooofy.arclight.android.player

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.PauseClock
import java.util.Date

private const val MILLIS_PER_MINUTE = 60_000L
private const val MILLIS_PER_SECOND = 1_000

@Composable
fun rememberPauseClock(remainingSeconds: Double, speed: Double): PauseClock {
    val format = DateFormat.getTimeFormat(LocalContext.current)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MILLIS_PER_MINUTE - now % MILLIS_PER_MINUTE)
            now = System.currentTimeMillis()
        }
    }
    val endsAt = now + (remainingSeconds / speed * MILLIS_PER_SECOND).toLong()
    return PauseClock(format.format(Date(now)), format.format(Date(endsAt)))
}
