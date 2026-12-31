package studio.surfaces.timeline

import androidx.compose.foundation.layout.Box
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
@Suppress("LongParameterList")
internal fun nightBoard(
    view: NightView,
    modifier: Modifier = Modifier,
    glide: NightGlide = rememberGlide(view),
    coach: NightCoach? = null,
    said: Said = {},
    onDesk: (NightDesk) -> Unit = {},
) {
    val still = Studio.reduceMotion
    val bite = rememberUpdatedState(nightTick())
    LaunchedEffect(view, glide) {
        launch { view.peek.follow(view, glide, still) }
        launch { snapshotFlow { view.arrival }.collectLatest { view.fall(still) } }
        snapshotFlow { view.marks.silence }.collectLatest { view.marks.grow(still) { bite.value() } }
    }
    val hand = { desk: NightDesk -> Modifier.pointerInput(view, desk, glide) { nightHand(view, desk, glide) } }
    nightPage(view, modifier, onDesk, hand, said) { desk -> if (coach != null) coachOnBoard(view, desk, coach) }
}

@Composable
internal fun rememberGlide(view: NightView): NightGlide {
    val still = Studio.reduceMotion
    val scope = rememberCoroutineScope()
    return remember(view, scope, still) { NightGlide(view, scope, still) }
}

/** The same without a hand: it shows what the view says and moves nothing. [over] lies on the threads. */
@Composable
@Suppress("LongParameterList")
internal fun nightPage(
    view: NightView,
    modifier: Modifier = Modifier,
    onDesk: (NightDesk) -> Unit = {},
    hand: (NightDesk) -> Modifier = { Modifier },
    said: Said = {},
    over: @Composable (NightDesk) -> Unit = {},
) {
    BoxWithConstraints(modifier.clipToBounds()) {
        val (tallest, clocks) = maxHeight * LOW to maxHeight * CLOCKS
        val desk = rememberDesk(view.night, maxWidth.value.toDouble(), nightStyle())
        SideEffect { onDesk(desk) }
        Column(Modifier.fillMaxSize()) {
            clockChips(view, clocks)
            nightHeads(view, desk)
            Box(Modifier.fillMaxWidth().weight(REST)) {
                nightCanvas(view, desk, Modifier.fillMaxSize().then(hand(desk)))
                over(desk)
            }
        }
        nightSays(view, tallest, Modifier.align(Alignment.BottomCenter), said)
    }
}

private const val REST = 1f

/** More than half of the night stays in sight. */
internal const val LOW = 0.45f

/** Of the board, for the clocks over it. */
internal const val CLOCKS = 0.33f
