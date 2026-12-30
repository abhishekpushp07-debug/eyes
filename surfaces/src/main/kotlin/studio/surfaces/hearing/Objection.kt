package studio.surfaces.hearing

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.Haptics

/** What is left of a breath. With [untilMs], its end on the clock of the phone, it runs; without it stands. */
@Immutable
internal data class BreathTime(
    val totalMs: Long,
    val leftMs: Long = totalMs,
    val untilMs: Long? = null,
    /** Nobody's clock runs: the answer waits until he has decided, and he may let it pass. */
    val untimed: Boolean = false,
) {
    fun leftAt(now: Long): Long = (untilMs?.minus(now) ?: leftMs).coerceIn(AT_ONCE, leftMs)
}

/**
 * The breath between a question and its answer. One touch ends it, and only once. The very end belongs to the answer.
 * Whoever was still tapping when it began has not objected: a touch counts when it comes down after [READY_MS]. That is a part
 * of the breath: whoever comes back to one that has begun long ago is not kept waiting again.
 */
@Stable
internal class Breath(
    private val time: BreathTime,
    private val now: () -> Long,
    private val ends: (objected: Boolean) -> Unit,
) {
    private val began = now()
    private val readyMs = (READY_MS - time.totalMs + time.leftAt(began)).coerceAtLeast(AT_ONCE)
    private var at by mutableLongStateOf(began)

    /** He has decided, and the room has not answered yet. */
    var over: Boolean by mutableStateOf(false)
        private set
    val untimed: Boolean get() = time.untimed

    /** For the draw phase: 0 at the question, 1 at the answer. */
    val spent: Float get() = END - time.leftAt(at).toFloat() / time.totalMs

    /** For the draw phase: 1 as soon as a touch counts. */
    val ready: Float get() = if (readyMs == AT_ONCE) END else ((at - began).toFloat() / readyMs).coerceAtMost(END)

    /** False when it did not count. */
    fun touch(objects: Boolean): Boolean {
        val moment = now()
        if (over || moment - began < readyMs || time.leftAt(moment) == AT_ONCE) return false
        at = moment
        over = true
        ends(objects)
        return true
    }

    /** A word that nobody has taken can be said again: he must not sit before a dead button while his time runs out. */
    suspend fun run() {
        if (over) {
            delay(UNHEARD_MS)
            over = false
        }
        while (!over && (ready < END || (time.untilMs != null && spent < END))) withFrameNanos { if (!over) at = now() }
    }
}

/** The line that is still to come gets warm, from its number on, as paper does under a lamp. It is no bar: it has no edge anywhere. */
@Composable
internal fun Modifier.warmedBy(
    breath: Breath,
    look: RecordLook,
): Modifier {
    val steps = if (Studio.reduceMotion) TENTHS else HAIRS
    val spent by remember(breath, steps) { derivedStateOf { (breath.spent * steps).toInt().toFloat() / steps } }
    val warm = look.ink.flag.copy(alpha = WARM)
    return drawWithCache {
        val number = Offset(look.margin.toPx() * HALF, size.height * ROW)
        val high = size.height * HALF
        val glow =
            Brush.radialGradient(
                START to warm,
                CORE to warm,
                END to warm.copy(alpha = START),
                center = number,
                radius = high,
            )
        onDrawBehind {
            // As wide as the margin at first, and at the end beyond the far edge of the page.
            val wide = look.margin.toPx() + size.width * REACH * spent
            // Light ends with the paper on both sides, and runs out by itself above and below.
            clipRect(top = -high, bottom = size.height + high) {
                scale(wide / high, END, number) { drawCircle(glow, high, number) }
            }
        }
    }
}

/**
 * Lies exactly over his papers, where his thumb is. Nothing else on the screen makes room for it. When the answer came first, his
 * finger may still be on its way: for a moment more there is only wood, or it would pull up a paper or send him out of the room.
 */
@Composable
internal fun BoxScope.overHisPapers(breath: Breath?) {
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(breath == null) {
        if (breath == null && late) delay(READY_MS)
        late = breath != null
    }
    if (breath !=
        null
    ) {
        standUp(breath, Modifier.matchParentSize())
    } else if (late) {
        Box(Modifier.matchParentSize().woodOnly())
    }
}

@Composable
private fun standUp(
    breath: Breath,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(breath, breath.over) { breath.run() }
    Row(
        modifier
            .background(Studio.colors.onPaper)
            // Beside the words there is only wood. The papers under it are out of reach.
            .woodOnly()
            .padding(start = SIDE.dp, top = COLUMN.dp, end = SIDE.dp),
        Arrangement.spacedBy(SIDE.dp),
    ) {
        if (breath.untimed) word(PASS, breath, objects = false)
        word(OBJECT, breath, objects = true)
    }
}

private fun Modifier.woodOnly(): Modifier = pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } }

/** It counts when the finger comes down: whoever touched it in time has not lost his word by lifting the finger too late. */
@Composable
private fun RowScope.word(
    key: String,
    breath: Breath,
    objects: Boolean,
) {
    val ink = recordLook().ink
    val label = Studio.lexicon.text(key)
    val senses = rememberUpdatedState(LocalHapticPlayer.current)
    val still = Studio.reduceMotion
    val touch =
        remember(breath, objects) { { breath.touch(objects).also { if (it) senses.value?.invoke(Haptics.tick) } } }
    val own = if (breath.over) lerp(ink.own, ink.words, SUNK) else ink.own
    Box(
        Modifier
            .weight(if (objects) END else PASSING)
            .fillMaxHeight()
            .graphicsLayer {
                alpha =
                    if (breath.ready < END) {
                        if (still) {
                            DIM
                        } else {
                            DIM + (END - DIM) * breath.ready
                        }
                    } else {
                        END
                    }
            }.background(if (objects) own else ink.paper, PAPER_EDGE)
            .pointerInput(breath) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    val _ = touch()
                }
            }.semantics(mergeDescendants = true) {
                role = Role.Button
                onClick { touch() }
            }.padding(horizontal = COLUMN.dp),
        Alignment.Center,
    ) {
        val style = if (objects) Studio.type.header else Studio.type.label
        Text(label, style = style.copy(textAlign = TextAlign.Center), color = if (objects) ink.paper else ink.words)
    }
}

private const val OBJECT = "hearing.breath.object"
private const val PASS = "hearing.breath.pass"
private const val READY_MS = 600L
private const val UNHEARD_MS = 1_000L
private const val HAIRS = 1_000
private const val TENTHS = 10
private const val WARM = 0.38f
private const val CORE = 0.5f
private const val HALF = 0.5f
private const val ROW = 0.64f
private const val REACH = 1.35f
private const val PASSING = 0.6f
private const val SUNK = 0.35f
private const val DIM = 0.4f
