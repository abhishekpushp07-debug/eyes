package studio.surfaces.wall

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import studio.engine.query.FilmQuestion.Ask
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.script.model.story.LanePart
import studio.script.model.story.WallSpec
import studio.script.model.story.camera
import studio.script.model.story.gap
import studio.script.model.story.minutes
import studio.script.model.words.P54Words
import studio.surfaces.answer.AnswerChoices
import studio.surfaces.answer.Asked
import studio.surfaces.answer.HeldAnswer
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import kotlin.math.roundToInt

/** The minutes that no camera saw, one dark band through all lanes and behind them. It is there whenever it is there. */
@Composable
internal fun HoleBands(
    state: WallState,
    modifier: Modifier,
) {
    val edge = Studio.colors.outline
    // The times of the lanes are read on it, so by day it is a shade only.
    val dark = if (Studio.colors.surface2.luminance() > HALF_LIGHT) SHADE else DARK
    val chosen = Studio.colors.accent
    Spacer(
        modifier.graphicsLayer().drawBehind {
            val length = state.wall.span.lengthMs
            for (hole in state.lanes.holes) {
                val from = size.width * hole.from / length
                val until = size.width * hole.until / length
                val box = Size(until - from, size.height)
                val color = if (hole == state.marked) chosen else edge
                drawRect(Color.Black, Offset(from, NONE), box, alpha = dark)
                clipRect(from, NONE, until, size.height) {
                    val apart = APART.dp.toPx()
                    var y = -box.width
                    while (y < size.height) {
                        drawLine(color, Offset(from, y + box.width), Offset(until, y), HAIR.dp.toPx(), alpha = FAINT)
                        y += apart
                    }
                }
                for (x in listOf(from, until)) {
                    drawLine(color, Offset(x, NONE), Offset(x, size.height), HAIR.dp.toPx())
                }
            }
        },
    )
}

/** Each band by name, for whoever does not see it. A finger marks it through [marks]. */
@Composable
internal fun HoleNames(
    state: WallState,
    modifier: Modifier,
) {
    val holes by remember(state) { derivedStateOf { state.lanes.holes.map { it.minutes() } } }
    for ((index, minutes) in holes.withIndex()) {
        val hole = { state.lanes.holes.getOrNull(index) }
        val name = state.wall.unseen(Studio.lexicon, minutes)
        Spacer(
            modifier.over(state.wall.span.lengthMs, hole).semantics {
                role = Role.Button
                contentDescription = name
                selected = state.marked == hole()
                onClick {
                    hole()?.let(state::mark)
                    true
                }
            },
        )
    }
}

/**
 * A short touch on a band marks it, on any lane, from [start] to [end] of which the line goes. The touch is taken only
 * when the finger is up again: held or drawn away, it still belongs to the lane or to the line.
 */
internal fun Modifier.marks(
    state: WallState,
    start: Dp,
    end: Dp,
): Modifier =
    pointerInput(state, start, end) {
        val line = size.width - (start + end).toPx()
        awaitEachGesture {
            val x = awaitFirstDown(false, PointerEventPass.Initial).position.x - start.toPx()
            val hole = state.lanes.holes.firstOrNull { x in it.reach(line, state.wall.span.lengthMs, TARGET.dp.toPx()) }
            if (hole == null || state.walk.now is Way.Out) return@awaitEachGesture
            val up =
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    waitForUpOrCancellation(PointerEventPass.Initial)
                }
            if (up == null) return@awaitEachGesture
            up.consume()
            state.mark(hole)
        }
    }

/** Its place on a line of [width], as wide as a finger at [least]. */
private fun LanePart.reach(
    width: Float,
    length: Long,
    least: Float,
): ClosedFloatingPointRange<Float> {
    val middle = width * (from + until) / HALF / length
    val half = maxOf(width * (until - from) / length, least) / HALF
    return middle - half..middle + half
}

private fun Modifier.over(
    length: Long,
    hole: () -> LanePart?,
): Modifier =
    layout { measurable, room ->
        val reach = hole()?.reach(room.maxWidth.toFloat(), length, TARGET.dp.toPx()) ?: NONE..NONE
        val wide = (reach.endInclusive - reach.start).roundToInt()
        val box = measurable.measure(Constraints.fixed(wide, room.maxHeight))
        layout(room.maxWidth, room.maxHeight) { box.place(reach.start.roundToInt(), TOP) }
    }

internal fun WallSpec.unseen(
    words: Lexicon,
    minutes: LongRange,
): String =
    words.text(
        P54Words.HOLE,
        "from" to (span.starts + minutes.first).clock.format(),
        "to" to (span.starts + minutes.last).clock.format(),
    )

/**
 * What can be done with the hole he marked. It takes its place from the lanes, all of it with the largest letters, so it
 * can be put away here as well. When even that is too little the words scroll and never the buttons.
 */
@Composable
internal fun HoleBar(
    state: WallState,
    asked: Asked,
    answers: WallAnswers,
) {
    val marked by remember(state) { derivedStateOf { state.marked?.let { it.minutes() to state.wall.gap(it) } } }
    val (minutes, target) = marked ?: return
    var kept by remember(target) { mutableStateOf(false) }
    val space = Studio.dimens
    val words = Studio.lexicon
    Column(
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.surface2)
            .padding(space.space12, space.space8),
        Arrangement.spacedBy(space.space8),
    ) {
        Row(Modifier.weight(ALL, fill = false), verticalAlignment = Alignment.CenterVertically) {
            val scrolls = Modifier.weight(ALL).verticalScroll(rememberScrollState())
            Text(state.wall.unseen(words, minutes), scrolls, style = Studio.type.meta)
            Pressable({ state.marked?.let(state::mark) }, description = words.text(LexKeys.EVIDENCE_REMOVE)) {
                Icon(Icons.Close, null, tint = Studio.colors.onSurfaceMedium)
            }
        }
        AnswerChoices {
            answers.keep?.let { keep ->
                val count = (minutes.last - minutes.first).toString()
                val word = if (kept) words.text(P54Words.KEPT) else words.text(P54Words.KEEP_HOLE, "count" to count)
                SecondaryButton(word, {
                    kept = true
                    keep(target)
                }, enabled = !kept)
            }
            answers.give?.let { HeldAnswer(words.text(P54Words.GIVE), target, asked, give = it) }
        }
    }
}

/** What the page can do with a target: give it as the answer to its question, or keep it for later. */
@Immutable
internal class WallAnswers(
    val give: ((Target) -> Unit)? = null,
    val keep: ((Target) -> Unit)? = null,
    val asks: ImmutableSet<Ask> = persistentSetOf(),
) {
    /** The way as he walked it, or the camera in front where the question wants one alone. */
    fun camera(state: WallState): Target? {
        val one = if (Ask.CAMERA in asks) state.wall.camera(state.front) else null
        return state.walk.trail.answer
            .takeIf { one == null || Ask.WAY in asks } ?: one
    }
}

private const val ALL = 1f
private const val TARGET = 48
private const val HALF = 2
private const val HAIR = 1
private const val APART = 8
private const val DARK = 0.5f
private const val SHADE = 0.18f
private const val HALF_LIGHT = 0.5f
private const val FAINT = 0.5f
private const val NONE = 0f
private const val TOP = 0
