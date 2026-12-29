package studio.surfaces.timeline

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier

/** The names and the threads that hang from them. [onDesk] hears of every new layout of the words. */
@Composable
internal fun nightBoard(
    view: NightView,
    modifier: Modifier = Modifier,
    onDesk: (NightDesk) -> Unit = {},
) {
    LaunchedEffect(view) { view.letFall() }
    BoxWithConstraints(modifier) {
        val desk = rememberDesk(view.night, maxWidth.value.toDouble(), nightStyle())
        SideEffect { onDesk(desk) }
        Column(Modifier.fillMaxSize()) {
            nightHeads(view, desk.columns)
            nightCanvas(view, desk, Modifier.fillMaxWidth().weight(REST))
        }
    }
}

private suspend fun NightView.letFall() {
    if (elapsed >= TOGETHER) return
    val start = withFrameNanos { it }
    while (elapsed < TOGETHER) withFrameNanos { elapsed = (it - start) / MILLI }
}

private const val REST = 1f
private const val MILLI = 1_000_000.0
