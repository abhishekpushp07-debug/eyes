package studio.surfaces.timeline

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import studio.ui.kit.Studio

/** The names and the threads that hang from them. [onDesk] hears of every new layout of the words. */
@Composable
internal fun nightBoard(
    view: NightView,
    modifier: Modifier = Modifier,
    onDesk: (NightDesk) -> Unit = {},
) {
    val still = Studio.reduceMotion
    val scope = rememberCoroutineScope()
    val glide = remember(view, scope, still) { NightGlide(view, scope, still) }
    val bite = rememberUpdatedState(nightTick())
    LaunchedEffect(view, glide) {
        launch { view.peek.follow(view, glide, still) }
        launch { snapshotFlow { view.arrival }.collectLatest { view.fall(still) } }
        snapshotFlow { view.marks.silence }.collectLatest { view.marks.grow(still) { bite.value() } }
    }
    nightPage(view, modifier, onDesk) { desk ->
        Modifier.pointerInput(view, desk, glide) { nightHand(view, desk, glide) }
    }
}

/** The same without a hand: it shows what the view says and moves nothing. */
@Composable
internal fun nightPage(
    view: NightView,
    modifier: Modifier = Modifier,
    onDesk: (NightDesk) -> Unit = {},
    hand: (NightDesk) -> Modifier = { Modifier },
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val tallest = maxHeight * LOW
        val desk = rememberDesk(view.night, maxWidth.value.toDouble(), nightStyle())
        SideEffect { onDesk(desk) }
        Column(Modifier.fillMaxSize()) {
            clockChips(view)
            nightHeads(view, desk)
            nightCanvas(view, desk, Modifier.fillMaxWidth().weight(REST).then(hand(desk)))
        }
        factPeek(view, tallest, Modifier.align(Alignment.BottomCenter))
    }
}

private const val REST = 1f

/** More than half of the night stays in sight. */
private const val LOW = 0.45f
