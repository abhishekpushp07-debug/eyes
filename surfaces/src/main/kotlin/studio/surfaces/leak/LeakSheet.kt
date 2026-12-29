package studio.surfaces.leak

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.words.P61Words
import studio.ui.kit.Studio
import kotlin.math.roundToInt

/** The sentence, his own messages under it, and below them what the question asks for. */
@Composable
internal fun leakSheet(
    page: LeakPage,
    state: LeakState,
    answer: (Input.Submit) -> Unit,
) {
    val colors = Studio.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.surface0)) {
        val third = maxHeight / THIRD
        Column {
            BasicText(
                page.prompt,
                Modifier.padding(INSET_DP.dp).semantics { heading() },
                Studio.type.header.copy(color = colors.onSurfaceHigh),
            )
            board(page, state, Modifier.weight(FILL).fillMaxWidth(), answer)
            if (page.faces.isNotEmpty()) leakPeople(page.faces, third) { answer(page.face(it)) }
        }
    }
}

@Composable
private fun board(
    page: LeakPage,
    state: LeakState,
    modifier: Modifier,
    answer: (Input.Submit) -> Unit,
) {
    val travel = remember(state) { StripTravel(state) }
    val lay = rememberLaying(state, travel)
    val scroll = rememberScrollState()
    LaunchedEffect(travel) {
        // He comes back from another chat and finds the strip where he laid it.
        withFrameNanos {}
        if (state.under != null) scroll.scrollTo(travel.top().roundToInt())
    }
    val inset = modifier.verticalScroll(scroll).padding(horizontal = INSET_DP.dp)
    stripBoard(page.mine.keys.toList(), state, travel, inset) {
        strip(page.came, state, travel, lay)
        for ((message, line) in page.mine) {
            key(message) {
                val lies = state.under == message
                Column(horizontalAlignment = Alignment.End) {
                    bubble(line, state.takeIf { lies }) { lay { state.touch(message) } }
                    if (lies && page.faces.isEmpty()) mine { answer(page.mine(message)) }
                }
            }
        }
    }
}

/** Lets the strip go to where [move] sends it. One tick, the same on every message: the hand must not know more than he. */
@Composable
private fun rememberLaying(
    state: LeakState,
    travel: StripTravel,
): (move: () -> Unit) -> Unit {
    val still = Studio.reduceMotion
    val feel = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var way by remember(travel) { mutableStateOf<Job?>(null) }
    return remember(state, travel, still, feel) {
        { move ->
            way?.cancel()
            travel.take()
            val before = state.under
            move()
            if (state.under != before) feel.performHapticFeedback(HapticFeedbackType.SegmentTick)
            if (still) {
                travel.part = StripTravel.END
            } else {
                way =
                    scope.launch {
                        animate(StripTravel.START, StripTravel.END, animationSpec = glide) { part, _ ->
                            travel.part =
                                part
                        }
                    }
            }
        }
    }
}

/** One of his messages, as it looks in the chat. [laid] is null while the strip is elsewhere. */
@Composable
private fun bubble(
    line: LeakLine,
    laid: LeakState?,
    touch: () -> Unit,
) {
    val colors = Studio.colors
    val lexicon = Studio.lexicon
    val spoken = lexicon.line(line, laid)
    val label = lexicon.text(if (laid != null) P61Words.LEAK_LIFT else P61Words.LEAK_LAY)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = TOUCH_DP.dp)
            .clip(Studio.shapes.bubble)
            .background(colors.bubbleOut)
            .clickable(role = Role.Button, onClick = touch)
            .clearAndSetSemantics {
                contentDescription = spoken
                selected = laid != null
                onClick(label) {
                    touch()
                    true
                }
            }.padding(horizontal = PAD_DP.dp, vertical = EDGE_DP.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            line.words.inked(laid?.same?.map { it.there }, colors.onBubbleOut),
            style = Studio.type.body.copy(color = colors.onBubbleOut),
        )
    }
    BasicText(
        line.head,
        Modifier.padding(top = HAIR_DP.dp).clearAndSetSemantics {},
        Studio.type.meta.copy(color = colors.onSurfaceMedium),
    )
}

/** Nothing is taken for an answer before he presses this. */
@Composable
private fun mine(press: () -> Unit) {
    val colors = Studio.colors
    Box(
        Modifier
            .padding(top = GAP_DP.dp)
            .clip(Studio.shapes.bubble)
            .background(colors.accent)
            .clickable(role = Role.Button, onClick = press)
            .heightIn(min = TOUCH_DP.dp)
            .padding(horizontal = INSET_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(Studio.lexicon.text(P61Words.LEAK_MINE), style = Studio.type.label.copy(color = colors.onAccent))
    }
}

/** A strip of paper. Let go over a message it stays there, anywhere else it goes back to where it came from. */
@Composable
private fun strip(
    came: LeakLine,
    state: LeakState,
    travel: StripTravel,
    lay: (() -> Unit) -> Unit,
) {
    val colors = Studio.colors
    val spoken = Studio.lexicon.line(came)
    Column(
        Modifier
            .fillMaxWidth()
            .draggable(
                rememberDraggableState(travel::pull),
                Orientation.Vertical,
                onDragStarted = { travel.take() },
                onDragStopped = { lay(travel::drop) },
            ).padding(horizontal = HAIR_DP.dp)
            .shadow(LIFT_DP.dp)
            .background(colors.paper)
            .padding(horizontal = PAD_DP.dp, vertical = GAP_DP.dp)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        val ranges = state.same.map { it.here }.takeIf { state.under != null }
        BasicText(came.words.inked(ranges, colors.onPaper), style = Studio.type.body.copy(color = colors.onPaper))
        BasicText(came.head, style = Studio.type.meta.copy(color = colors.onPaper.copy(PALE)))
    }
}

/** The words that both have stay in full ink, the others go pale. Null: nothing lies on anything. */
internal fun String.inked(
    ranges: List<IntRange>?,
    ink: Color,
): AnnotatedString =
    buildAnnotatedString {
        append(this@inked)
        if (ranges == null) return@buildAnnotatedString
        addStyle(SpanStyle(color = ink.copy(PALE)), FIRST, length)
        for (range in ranges) addStyle(SpanStyle(color = ink), range.first, range.last.inc())
    }

/** With [laid], the words that the strip on it has too. */
private fun Lexicon.line(
    line: LeakLine,
    laid: LeakState? = null,
): String {
    val message = text(P61Words.LEAK_LINE, "name" to line.name, "time" to line.minute, "words" to line.words)
    val both = laid?.both ?: return message
    val same = if (both.isEmpty()) text(P61Words.LEAK_NOTHING) else text(P61Words.LEAK_BOTH, "words" to both)
    return text(P61Words.LEAK_LAID, "line" to message, "both" to same)
}

private val glide = spring<Float>(stiffness = Spring.StiffnessMediumLow)

private const val FILL = 1f
private const val FIRST = 0
private const val THIRD = 3

/** The words that do not fit are read too: 4.5 to 1 on his bubble and on the paper, by day and at night. */
private const val PALE = 0.7f
private const val INSET_DP = 16
private const val PAD_DP = 12
private const val EDGE_DP = 18
private const val GAP_DP = 8
private const val HAIR_DP = 2
private const val LIFT_DP = 3
private const val TOUCH_DP = 48
