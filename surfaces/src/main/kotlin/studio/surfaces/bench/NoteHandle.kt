package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import studio.script.model.words.P62Words
import studio.surfaces.coach.CoachHint
import studio.surfaces.coach.Finger
import studio.surfaces.coach.Gesture
import studio.surfaces.coach.showGestureCoach
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer

/** Whether something has still to be shown, and what is done once it was: it is shown to a player once, for all titles. */
@Stable
public class PullCoach(
    internal val due: Boolean,
    internal val shown: () -> Unit,
) {
    private var told = false

    /** He has done it himself, or has seen it. A hand says so with every step, and it is kept once. */
    internal fun known() {
        if (!due || told) return
        told = true
        shown()
    }

    internal companion object {
        val Over: PullCoach = PullCoach(false) {}
    }
}

/**
 * A small handle on the wave of a note that has a bench. A pull down on it opens the note. Taps and strokes across the wave
 * seek as ever, and a pull beside the handle moves the chat. Whoever cannot pull has the same among the actions of the reader.
 */
@Composable
internal fun noteHandle(
    coach: PullCoach,
    open: () -> Unit,
    wave: @Composable () -> Unit,
) {
    val label = Studio.lexicon.text(P62Words.APART)
    val pull by rememberUpdatedState(open)
    val feel by rememberUpdatedState(LocalHapticPlayer.current)
    val tick = Studio.haptics.tick
    var way by remember { mutableFloatStateOf(ORIGIN) }
    var placed by remember { mutableStateOf(false) }
    Box(
        Modifier
            .onPlaced { placed = true }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                customActions =
                    listOf(
                        CustomAccessibilityAction(label) {
                            pull()
                            true
                        },
                    )
            }.pointerInput(tick) {
                pullsDown({ way = it }) {
                    feel?.invoke(tick)
                    pull()
                }
            },
    ) {
        wave()
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(FIRST, way.roundToInt()) }
                .size(GRIP_WIDE.dp, GRIP_HIGH.dp)
                .background(Studio.colors.accent, Studio.shapes.pill),
        )
        if (coach.due && placed) shownOnce(coach)
    }
}

/** A bubble that has come to rest shows the pull. One that leaves before the end has shown nothing. */
@Composable
private fun BoxScope.shownOnce(coach: PullCoach) {
    val still = Studio.reduceMotion
    val words = Studio.lexicon.text(P62Words.PULL)
    var hint by remember { mutableStateOf<CoachHint?>(null) }
    LaunchedEffect(still) {
        delay(REST_MS)
        hint = if (still) CoachHint.Caption(words) else CoachHint.Demo(PULL)
        delay(SHOWN_MS)
        coach.shown()
    }
    if (hint is CoachHint.Caption) {
        val style = Studio.type.label.copy(color = Studio.colors.onSurfaceHigh)
        val ground = Modifier.background(Studio.colors.surface2, Studio.shapes.pill).padding(Studio.dimens.space8)
        BasicText(words, Modifier.align(Alignment.Center).then(ground), style, maxLines = NEXT)
    } else {
        showGestureCoach(hint, Studio.colors.onSurfaceHigh, Studio.type.label, Modifier.matchParentSize())
    }
}

/** Only a finger that comes down on the handle and goes down first. Anything else is left to the wave and to the chat. */
private suspend fun PointerInputScope.pullsDown(
    moved: (Float) -> Unit,
    open: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (abs(down.position.x - size.width / HALF) > REACH.dp.toPx()) return@awaitEachGesture
    var way = ORIGIN
    val first =
        awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
            if (over > ORIGIN) change.consume()
            way = over
        } ?: return@awaitEachGesture
    val far = FAR.dp.toPx()
    var opened = false
    verticalDrag(first.id) { change ->
        way = (way + change.positionChange().y).coerceIn(ORIGIN, far)
        change.consume()
        if (way == far && !opened) {
            opened = true
            open()
        }
        moved(if (opened) ORIGIN else way)
    }
    moved(ORIGIN)
}

private val PULL =
    Gesture(Finger(WHOLE / HALF, WHOLE / HALF), Finger(WHOLE / HALF, WHOLE + WHOLE / HALF), P62Words.PULL)
private const val REACH = 24
private const val FAR = 32
private const val GRIP_WIDE = 24
private const val GRIP_HIGH = 4
private const val REST_MS = 700L
private const val SHOWN_MS = 1_200L
