package studio.surfaces.hearing

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.roundToInt

/**
 * The room above the page, dim, with the light on whoever speaks. [folded] leaves one line of it.
 * [wall] is the clock on the wall of a room in which somebody may be held only so long. [still] is the title's own picture of the room; without one the room is drawn.
 */
@Composable
internal fun room(
    plan: RoomPlan,
    folded: Boolean,
    modifier: Modifier = Modifier,
    wall: WallTime? = null,
    still: (@Composable () -> Unit)? = null,
) {
    val lexicon = Studio.lexicon
    val spoken = plan.spoken(lexicon)
    val said = Modifier.clearAndSetSemantics { contentDescription = spoken }
    // What a touch on the clock says stands there until the story's time moves on, or a second touch.
    var told by remember(wall) { mutableStateOf(false) }
    val hours = wall?.takeIf { told }?.spoken(lexicon)
    Box(modifier.fillMaxWidth().background(Studio.colors.onPaper)) {
        if (folded) {
            Row(Modifier.heightIn(min = Studio.dimens.minTouchTarget), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hours ?: plan.now(lexicon),
                    said.weight(WHOLE).padding(horizontal = INSET.dp, vertical = LINE_ROOM.dp),
                    Studio.type.bodySmall,
                    Studio.colors.paper,
                )
                if (wall != null) wallClock(wall, { told = !told })
            }
        } else {
            Box(Modifier.height(STRIP.dp).fillMaxWidth().clipToBounds()) {
                people(plan, still, said)
                val corner = if (plan.across) Alignment.TopCenter else Alignment.TopEnd
                if (hours != null) wallWords(hours)
                if (wall != null) wallClock(wall, { told = !told }, Modifier.align(corner).padding(LINE_ROOM.dp))
            }
        }
    }
}

/** Whether the page has its place below the whole room. Not the letters decide it, but what is left for them: [height] in pixels. */
@Composable
internal fun hasPlace(height: Int): Boolean =
    with(LocalDensity.current) {
        height >=
            (STRIP + PAGE * fontScale).dp.roundToPx()
    }

/** Along the lower edge like the words under a film. Whoever listens has heard them from the clock itself. */
@Composable
private fun BoxScope.wallWords(words: String) =
    Text(
        words,
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(Studio.colors.onPaper)
            .padding(horizontal = INSET.dp, vertical = LINE_ROOM.dp)
            .clearAndSetSemantics {},
        Studio.type.bodySmall.copy(textAlign = TextAlign.Center),
        Studio.colors.paper,
    )

@Composable
private fun BoxScope.people(
    plan: RoomPlan,
    still: (@Composable () -> Unit)?,
    said: Modifier,
) {
    val present = plan.seats.map { seat -> key(seat.id) { Presence(eased(seat.speaks), eased(seat.floor)) } }
    val colors = Studio.colors
    if (still != null) still()
    val scene = if (still == null) said.drawnRoom(plan, present, colors) else said.lowerThird(colors)
    Box(scene.fillMaxSize())
    names(plan, onPicture = still != null)
}

/** How much light is on somebody, and how far that person has stood up. */
internal class Presence(
    val lit: State<Float>,
    val up: State<Float>,
)

@Composable
private fun eased(on: Boolean): State<Float> =
    animateFloatAsState(
        if (on) END else START,
        if (Studio.reduceMotion) snap() else MotionTokens.timed(RISING_MS),
        label = "room",
    )

/** Every name under its seat; on a picture they stand side by side along the lower edge. */
@Composable
private fun names(
    plan: RoomPlan,
    onPicture: Boolean,
) {
    Layout(
        content = { for (seat in plan.seats) key(seat.id) { name(seat) } },
        modifier = Modifier.fillMaxWidth().fillMaxHeight().clearAndSetSemantics { },
    ) { labels, room ->
        val share = room.maxWidth / plan.seats.size
        val shown =
            labels.mapIndexed { at, label ->
                val width = if (onPicture) share else (plan.places[at].width * room.maxWidth).roundToInt()
                label.measure(room.copy(minWidth = width, maxWidth = width, minHeight = NONE))
            }
        layout(room.maxWidth, room.maxHeight) {
            for ((at, label) in shown.withIndex()) {
                val place = plan.places[at]
                val middle = if (onPicture) (at + MIDDLE) * share else place.x * room.maxWidth
                val foot = if (onPicture || place.spot != Spot.BENCH) END else BENCH_FOOT
                label.place(
                    (middle - label.width * MIDDLE).roundToInt(),
                    (foot * room.maxHeight).roundToInt() - label.height,
                )
            }
        }
    }
}

@Composable
private fun name(seat: RoomSeat) {
    val paper = Studio.colors.paper
    Text(
        seat.name.orEmpty(),
        Modifier.padding(horizontal = NAME_GAP.dp, vertical = NAME_FOOT.dp),
        Studio.type.meta.copy(textAlign = TextAlign.Center),
        if (seat.speaks) paper else paper.copy(alpha = DIM),
        maxLines = ONE,
        overflow = TextOverflow.Ellipsis,
    )
}

internal const val STRIP = 132

/** What the record, his words and his table need below the room at letters of 1.0. Larger letters need as much more. */
private const val PAGE = 340
private const val WHOLE = 1f
private const val MIDDLE = 0.5f
private const val INSET = 16
private const val LINE_ROOM = 8
private const val NAME_GAP = 4
private const val NAME_FOOT = 3
private const val DIM = 0.76f
private const val RISING_MS = 320
