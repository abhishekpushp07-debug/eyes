package studio.surfaces.bench

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.kernel.Lexicon
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * The one place under the line. A finger, the run-out after it, or the player moves it, never two of them at once.
 * A hand on the strip tells the player what is [under] the line, and when it is [off] again: what was playing plays on.
 * It never leaves [within].
 */
@Stable
internal class Reel(
    startMs: Long = START,
    private val running: () -> Boolean = { false },
    private val under: (Long) -> Unit = {},
    private val within: LongRange = START..Long.MAX_VALUE,
    private val off: () -> Unit = {},
) {
    var placeMs: Long by mutableLongStateOf(startMs)
        private set

    /** The place as the reader says it. While the strip runs by itself it stays, or he would talk into what is to be heard. */
    var toldMs: Long by mutableLongStateOf(startMs)
        private set
    private var run: Job? = null

    /** A finger on the strip holds it still. True when it was moving, so that the finger has it at once. */
    fun hold(): Boolean {
        val moving = run?.isActive == true || running()
        run?.cancel()
        under(placeMs)
        return moving
    }

    fun move(ms: Long) {
        val to = ms.coerceIn(within)
        if (to == placeMs) return
        placeMs = to
        toldMs = to
        under(to)
    }

    /** The player has come this far by itself. */
    fun follow(ms: Long) {
        placeMs = ms
    }

    /** The player has stopped. */
    fun stand() {
        toldMs = placeMs
    }

    /** A key has chosen a place: whatever still moved the strip is over. */
    fun jump(ms: Long) {
        run?.cancel()
        placeMs = ms
        toldMs = ms
    }

    fun rest() = off()

    fun letGo(
        scope: CoroutineScope,
        glide: Glide,
    ) {
        run =
            scope.launch {
                val start = withFrameNanos { it }
                var elapsed = ORIGIN
                while (!glide.over(elapsed)) {
                    elapsed = withFrameNanos { (it - start) / NANOS_PER_MS }
                    move(glide.at(elapsed))
                }
                rest()
            }
    }
}

/** The recording slides under a line that stands in the middle, so the finger never covers what it points at. */
@Composable
internal fun strip(
    scene: StripScene,
    reel: Reel,
    hands: () -> Hands,
    modifier: Modifier = Modifier,
    mark: () -> Mark = { NoMark },
) {
    val density = LocalDensity.current.density
    val tape = remember(density, scene) { Tape.strip(density, scene.lengthMs) }
    val scope = rememberCoroutineScope()
    val line = Studio.colors.accent
    val figures = rememberFigures()
    Spacer(
        modifier
            .clipToBounds()
            .place(reel, scene.lengthMs, Studio.lexicon) { here, there -> scene.bench.stop(here, there, hands().mix()) }
            .pointerInput(tape, reel) { slide(tape, reel, scope) }
            .drawWithCache {
                val brush = TapeBrush(scene, tape, density, figures.height)
                onDrawBehind {
                    val place = reel.placeMs
                    val middle = size.width / HALF
                    with(brush) {
                        val shift = middle - tape.px(place)
                        tape(shift, hands())
                        pin(shift, mark(), line)
                        line(middle, line)
                    }
                    with(figures) { write(place, middle) }
                }
            },
    )
}

/** The whole recording at once, for long ways. The reader has the strip itself for that and is spared this one. */
@Composable
internal fun stripMap(
    scene: StripScene,
    reel: Reel,
    hands: () -> Hands,
    modifier: Modifier = Modifier,
    mark: () -> Mark = { NoMark },
) {
    val density = LocalDensity.current.density
    val line = Studio.colors.accent
    Spacer(
        modifier
            .fillMaxWidth()
            .height(Studio.dimens.minTouchTarget)
            .clearAndSetSemantics {}
            .pointerInput(scene, reel) { point(scene.lengthMs, reel) }
            .drawWithCache {
                val map = Tape.map(size.width, scene.lengthMs)
                val brush = TapeBrush(scene, map, density, size.height * MAP_MARGIN, size.height * MAP_MARGIN)
                val sight = size.width / Tape.strip(density, scene.lengthMs).px(scene.lengthMs) * size.width
                onDrawBehind {
                    val x = map.px(reel.placeMs)
                    with(brush) {
                        tape(ORIGIN, hands())
                        pin(ORIGIN, mark(), line)
                        sight(x, sight, line)
                    }
                }
            },
    )
}

internal suspend fun PointerInputScope.slide(
    tape: Tape,
    reel: Reel,
    scope: CoroutineScope,
) = awaitEachGesture {
    val down = awaitFirstDown()
    val moving = reel.hold()
    val speed = VelocityTracker()
    speed.addPointerInputChange(down)
    var at = reel.placeMs.toDouble()
    val pull = { px: Float ->
        at = tape.pulled(at, px)
        reel.move(at.roundToLong())
        // At a stop the finger has the strip again as soon as it turns back.
        if (reel.placeMs != at.roundToLong()) at = reel.placeMs.toDouble()
    }
    // A strip that moves is caught where it is. One that rests waits until the finger means it.
    val first =
        if (moving) {
            down
        } else {
            awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                pull(over)
            }
        }
    val lifted =
        first != null &&
            horizontalDrag(first.id) { change ->
                speed.addPointerInputChange(change)
                pull(change.positionChange().x)
                change.consume()
            }
    // How long it lay still before it was lifted is known only now.
    currentEvent.changes.firstOrNull { it.id == down.id }?.let(speed::addPointerInputChange)
    if (lifted) reel.letGo(scope, tape.glide(reel.placeMs, speed.calculateVelocity().x)) else reel.rest()
}

private suspend fun PointerInputScope.point(
    lengthMs: Long,
    reel: Reel,
) = awaitEachGesture {
    val map = Tape.map(size.width.toFloat(), lengthMs)
    val down = awaitFirstDown()
    reel.hold()
    reel.move(map.ms(down.position.x))
    down.consume()
    horizontalDrag(down.id) { change ->
        reel.move(map.ms(change.position.x))
        change.consume()
    }
    reel.rest()
}

/** The reader hears the place where the strip rests, and moves by one second at a time, or less if it has to [stop]. */
@Composable
internal fun Modifier.place(
    reel: Reel,
    lengthMs: Long,
    words: Lexicon,
    stop: (here: Long, there: Long) -> Long,
): Modifier {
    val told by remember(reel) { derivedStateOf { reel.toldMs / TENTH_MS * TENTH_MS } }
    // A phone offers no step at the end of a slider, and a strip that runs is no longer where its place was told.
    val stands = told.coerceIn(TENTH_MS, maxOf(TENTH_MS, lengthMs - TENTH_MS))
    return semantics {
        contentDescription = words.text(P62Words.PLACE)
        stateDescription = words.spokenPlace(told)
        val seconds = lengthMs / SECOND_MS
        progressBarRangeInfo =
            ProgressBarRangeInfo(
                stands.toFloat() / SECOND_MS,
                ORIGIN..lengthMs.toFloat() / SECOND_MS,
                (seconds - NEXT).toInt().coerceAtLeast(FIRST),
            )
        setProgress { second ->
            if (!second.isFinite()) return@setProgress false
            val asked = (second * SECOND_MS).roundToLong()
            reel.hold()
            // A swipe is counted from the place that was told. The strip may have run on since then.
            val swipe = asked - stands
            val there = if (abs(swipe) <= SWIPE_MS) reel.placeMs + swipe else asked
            reel.move(stop(reel.placeMs, there.coerceIn(START, lengthMs)))
            reel.rest()
            true
        }
    }
}

private val NoMark = Mark()
private const val MAP_MARGIN = 0.25f
private const val NANOS_PER_MS = 1_000_000f
