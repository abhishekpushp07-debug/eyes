package studio.surfaces.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.action
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import kotlin.math.roundToInt
import kotlin.math.sign

/** His hand on the clocks over the threads. */
@Stable
internal class ClockHand(
    private val view: NightView,
    private val scope: CoroutineScope,
    private val still: Boolean,
    private val bite: () -> Unit,
) {
    private var job: Job? = null
    private var tapped: String? = null
    private var forgets: Job? = null

    /** [finger] is where he holds it, in dp from the left end of the handle. */
    fun take(
        dial: NightDial,
        finger: Float? = null,
    ) {
        job?.cancel()
        view.take(dial)
        view.turns.finger = finger
    }

    /** [way] is in dp. Left is earlier and right is later, whichever way this clock is wrong. */
    fun slide(
        dial: NightDial,
        way: Float,
    ) {
        if (!holds(dial)) return
        view.turns.finger = view.turns.finger?.plus(way)
        view.turns.turn(way / TRAVEL * sign(dial.offset.toDouble()))
    }

    /** Let go in between, it goes to the nearer of its two times. */
    fun leave(dial: NightDial) {
        if (!holds(dial)) return
        view.turns.finger = null
        rest(view.turns.part >= HALF)
    }

    /** Another finger may have taken another clock since. */
    private fun holds(dial: NightDial): Boolean = view.turns.turning?.dial == dial.id

    /** The same for a finger that cannot hold. */
    fun put(
        dial: NightDial,
        right: Boolean,
    ) {
        take(dial)
        rest(right)
    }

    private fun rest(right: Boolean) {
        if (view.choose(right)) bite()
        job = scope.launch { view.turns.rest(still) }
    }

    /** The first touch shows at once where it says so. A second one right after it turns the clock. */
    fun tap(dial: NightDial) {
        forgets?.cancel()
        val twice = tapped == dial.id
        tapped = dial.id.takeIf { !twice }
        if (twice) return put(dial, !view.turns.isRight(dial.id))
        view.marks.tell(dial)
        forgets =
            scope.launch {
                delay(TWICE)
                tapped = null
            }
    }

    /** The tool goes and takes its fingers off the glass first. A clock on the way to where he let it go is there at once. */
    fun drop() = view.turns.lie()

    private companion object {
        const val TRAVEL = 120.0
        const val HALF = 0.5
        const val TWICE = 300L
    }
}

/**
 * Every clock whose error he has read stands over the threads. Nothing here says that it still has to be turned. If they
 * would be higher than [most], they scroll.
 */
@Composable
internal fun clockChips(
    view: NightView,
    most: Dp = Dp.Unspecified,
) {
    val dials = view.night.dials
    if (dials.isEmpty()) return
    val still = Studio.reduceMotion
    val scope = rememberCoroutineScope()
    val bite by rememberUpdatedState(nightTick())
    val hand = remember(view, scope, still) { ClockHand(view, scope, still) { bite() } }
    DisposableEffect(hand) { onDispose(hand::drop) }
    Column(Modifier.fillMaxWidth().atMost(most)) {
        for (dial in dials) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                step(view, hand, dial, later = false)
                chip(view, hand, dial)
                step(view, hand, dial, later = true)
            }
        }
    }
}

/**
 * Plus is later and minus is earlier. Only one of them leads anywhere, for a clock knows two times. Who does not see its
 * row hears which clock it turns.
 */
@Composable
private fun step(
    view: NightView,
    hand: ClockHand,
    dial: NightDial,
    later: Boolean,
) {
    val right = later == dial.offset > NONE
    val ink = Studio.colors.onSurfaceMedium
    val says = listOf(dial.name, Studio.lexicon.text(if (right) P67Words.CLOCK_TURN else P67Words.CLOCK_BACK))
    val turns = view.turns.isRight(dial.id) != right
    Pressable({ hand.put(dial, right) }, enabled = turns, description = says.joinToString()) {
        Canvas(Modifier.padding(Studio.dimens.space16).size(Studio.dimens.space16)) {
            val (arm, wide) = SIGN.dp.toPx() to THIN.dp.toPx()
            drawLine(ink, center - Offset(arm, ZERO), center + Offset(arm, ZERO), wide, StrokeCap.Round)
            if (later) drawLine(ink, center - Offset(ZERO, arm), center + Offset(ZERO, arm), wide, StrokeCap.Round)
        }
    }
}

/**
 * The handle: he may take it anywhere. While he holds it the minutes stand beside his finger in place of the words, which
 * keep their room, so that no thread moves only because he took the clock.
 */
@Composable
private fun RowScope.chip(
    view: NightView,
    hand: ClockHand,
    dial: NightDial,
) {
    val density = LocalDensity.current.density
    val held by remember(view, dial) {
        derivedStateOf { view.turns.turning?.dial == dial.id && view.turns.finger != null }
    }
    val drag = rememberDraggableState { hand.slide(dial, it / density) }
    val asks = dial.id in view.asks
    val says = view.night.speech.run { if (asks) forgotten(dial) else clock(dial) }
    val right = view.turns.isRight(dial.id)
    val told = Studio.lexicon.text(P67Words.CLOCK_TOLD)
    val turns = Studio.lexicon.text(if (right) P67Words.CLOCK_BACK else P67Words.CLOCK_TURN)
    Pressable(
        { hand.tap(dial) },
        Modifier
            .weight(FULL.toFloat())
            .semantics { if (dial.told.isNotEmpty()) onClick(told, null) }
            .action(turns) { hand.put(dial, !right) }
            .liveRegion(polite = true)
            .draggable(
                drag,
                Orientation.Horizontal,
                onDragStarted = { hand.take(dial, it.x / density) },
                onDragStopped = { hand.leave(dial) },
            ),
        description = if (right) view.night.speech.right(dial) else says,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space12),
            Arrangement.spacedBy(Studio.dimens.space8),
            Alignment.CenterVertically,
        ) {
            face(view, dial)
            name(says, asks, held)
        }
        if (held) minutes(view, dial)
    }
}

/** The words stay in their place while the minutes run, only without ink. A clock that asks stands out. */
@Composable
private fun name(
    says: String,
    asks: Boolean,
    held: Boolean,
) {
    val ink = if (asks) Studio.colors.accent else Studio.colors.onSurfaceMedium
    Text(says, Modifier.drawWithContent { if (!held) drawContent() }, Studio.type.label, ink)
}

/** The clock of the paper with one hand. It leaves the same pale tick on the rim as its marks leave on the thread. */
@Composable
private fun face(
    view: NightView,
    dial: NightDial,
) {
    val (ink, rim) = Studio.colors.onSurfaceHigh to Studio.colors.onSurfaceLow
    Canvas(Modifier.size(Studio.dimens.space24)) {
        val (fine, round) = THIN.dp.toPx() to size.minDimension / SIDES
        val top = Offset(center.x, center.y - round + fine)
        drawCircle(rim, round - fine, style = Stroke(fine))
        drawLine(rim, top, top + Offset(ZERO, round / SIDES), fine)
        rotate(view.turns.lean(dial).toFloat()) {
            drawLine(ink, center, top + Offset(ZERO, fine + fine), fine + fine, StrokeCap.Round)
        }
    }
}

/** How far it is turned, on the side of his finger where there is more room. */
@Composable
private fun minutes(
    view: NightView,
    dial: NightDial,
) {
    val turned by remember(view, dial) { derivedStateOf { view.turns.minutes(dial) } }
    val face = Studio.dimens.space24 + Studio.dimens.space8
    Box(
        Modifier.fillMaxWidth().layout { words, room ->
            val start = face.roundToPx()
            val said = words.measure(room.copy(minWidth = NONE))
            layout(room.maxWidth, said.height) {
                val clear = FINGER.dp.toPx()
                val at = (view.turns.finger ?: ZERO).dp.toPx()
                val left = if (at > (room.maxWidth + start) / SIDES) at - clear - said.width else at + clear
                said.placeRelative(left.roundToInt().coerceIn(start, maxOf(start, room.maxWidth - said.width)), NONE)
            }
        },
    ) {
        Text(view.night.speech.length(turned), style = Studio.type.header, color = Studio.colors.accent, maxLines = ONE)
    }
}

private const val NONE = 0
private const val ONE = 1
private const val ZERO = 0f
private const val SIDES = 2f
private const val SIGN = 5
private const val THIN = 1.5f
