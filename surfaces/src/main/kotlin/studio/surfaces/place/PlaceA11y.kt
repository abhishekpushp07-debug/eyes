package studio.surfaces.place

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import studio.kernel.Lexicon
import studio.script.model.scene.Level
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.Side
import studio.script.model.scene.around
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/** Two steps, in centimetres. */
private const val NEAR = 200
private const val ONE = 1
private const val WHOLE = 1f
private const val NOTHING = 0
private const val BACK = 180f
private const val EIGHTH = 45.0

/** One thing or one end of the tape, told with the words that a player needs who does not see it. */
internal data class Told(
    val id: String,
    val words: String,
)

/**
 * What can be touched from where he is: things, or with the tape in his hand its ends. In the room it goes round him
 * and says nothing that no picture of this stand shows. From outside the floor he has opened comes first, then the floors
 * under it.
 */
internal fun PlaceRef.told(
    state: PlaceState,
    words: Lexicon,
): List<Told> {
    val names =
        if (state.tape == null) {
            things.spots.mapIndexed { index, it -> it.id to "${index.inc()}, ${it.label}" }.toMap()
        } else {
            things.tape.associate { it.id to it.label }
        }
    val where =
        if (state.at.showing == Showing.ROOM) around(state.at.stand, words) else outside(state.at, words)
    return where.mapNotNull { (id, way) ->
        names[id]?.let { name -> Told(id, listOfNotNull(way.ifEmpty { null }, name).joinToString(": ")) }
    }
}

private fun PlaceRef.around(
    stand: String,
    words: Lexicon,
): List<Pair<String, String>> =
    around(stands.first { it.id == stand }).map { thing ->
        val keys =
            listOfNotNull(
                thing.side?.let(sides::getValue),
                levels[thing.level],
                P68Words.NEAR.takeIf { thing.away <= NEAR },
            )
        thing.id to keys.joinToString { words.text(it) }.replaceFirstChar(Char::titlecase)
    }

private fun PlaceRef.outside(
    at: Whereabouts,
    words: Lexicon,
): List<Pair<String, String>> {
    val floor = floors.withIndex().associate { (index, it) -> it.id to it.name(index, words) }
    val points = things.spots.map { it.id to it.at } + things.tape.map { it.id to it.at }
    return points
        .filter { (id, point) -> shows(id, point, at) }
        .sortedBy { (_, point) -> point.floor != at.level }
        .map { (id, point) -> id to if (floors.size > ONE) floor.getValue(point.floor) else "" }
}

private val sides =
    mapOf(
        Side.AHEAD to P68Words.AHEAD,
        Side.RIGHT to P68Words.RIGHT,
        Side.BEHIND to P68Words.BEHIND,
        Side.LEFT to P68Words.LEFT,
    )
private val levels = mapOf(Level.UP to P68Words.HIGH, Level.DOWN to P68Words.LOW)

private fun PlaceRef.whereHeIs(
    at: Whereabouts,
    words: Lexicon,
): String {
    if (at.showing != Showing.ROOM) return words.text(P68Words.OUTSIDE, "name" to label)
    return words.text(P68Words.HERE, "name" to stands.first { it.id == at.stand }.label)
}

/**
 * The place in words, over the picture. It ends where the slip begins: a row under something that can be pressed is
 * read by nobody.
 */
@Composable
internal fun BoxScope.PlaceList(
    open: OpenPlace,
    slip: @Composable BoxScope.() -> Unit,
) {
    Column(Modifier.matchParentSize().background(Studio.colors.surface0)) {
        Rows(open, Modifier.weight(WHOLE))
        Box(Modifier.fillMaxWidth(), content = slip)
    }
}

/** A row does what a finger does on the thing itself. The chosen one stays in sight when a slip takes room. */
@Composable
private fun Rows(
    open: OpenPlace,
    modifier: Modifier,
) {
    val words = Studio.lexicon
    val state = open.state
    val rows = remember(open, state, words) { open.place.told(state, words) }
    val held = state.tape ?: listOfNotNull(state.thing)
    // Somewhere else the list begins at its top again. Its first line stays the same one, or a reader would not hear it change.
    val scroll = rememberSaveable(state.at, saver = ScrollState.Saver) { ScrollState(NOTHING) }
    // By the names of the rows. The heading has none.
    val heights = remember { mutableMapOf<String?, Int>() }
    val foot = {
        val to = rows.map { it.id }.indexOf(held.lastOrNull())
        val above = if (to < NOTHING) emptyList() else listOf(null) + rows.take(to.inc()).map { it.id }
        above.sumOf { heights[it] ?: NOTHING }
    }
    Column(
        modifier
            .fillMaxWidth()
            .background(Studio.colors.surface1)
            .shows(scroll, foot)
            .then(scrolls(scroll)),
    ) {
        Text(
            open.place.whereHeIs(state.at, words),
            Modifier
                .onSizeChanged { heights[null] = it.height }
                .fillMaxWidth()
                .padding(Studio.dimens.space16)
                .heading()
                .liveRegion(polite = true),
            Studio.type.header,
        )
        for (row in rows) {
            key(row.id) {
                Entry(row.words, row.id in held, Modifier.onSizeChanged { heights[row.id] = it.height }) {
                    open.touch(listOf(row.id))
                }
            }
        }
    }
}

@Composable
private fun Entry(
    words: String,
    chosen: Boolean,
    modifier: Modifier,
    onTouch: () -> Unit,
) {
    val colors = Studio.colors
    val size = Studio.dimens
    Pressable(onTouch, modifier.semantics { selected = chosen }) {
        Text(
            words,
            Modifier
                .fillMaxWidth()
                .padding(size.space8, size.space4)
                .background(if (chosen) colors.accent else colors.surface2, Studio.shapes.card)
                .padding(size.space8),
            color = if (chosen) colors.onAccent else colors.onSurfaceHigh,
        )
    }
}

/**
 * Moves the list before it is drawn, until what ends at [foot] is seen and clear of the soft edge. It moves only when
 * the foot or the room is another one, and leaves the list to the finger otherwise.
 */
@Composable
private fun Modifier.shows(
    scroll: ScrollState,
    foot: () -> Int,
): Modifier {
    val edge = Studio.dimens.space24
    val before = remember(scroll) { intArrayOf(NOTHING) }
    return layout { list, room ->
        val shown = list.measure(room)
        layout(shown.width, shown.height) {
            val hidden = foot() + edge.roundToPx() - shown.height
            val now = Snapshot.withoutReadObservation { scroll.value }
            if (hidden != before.single() && hidden > now) scroll.dispatchRawDelta((hidden - now).toFloat())
            before.fill(hidden)
            shown.place(IntOffset.Zero)
        }
    }
}

/** The list for everybody who does not see or does not touch the picture, and the turn of the head without a finger. */
@Composable
internal fun PlaceTurns(
    page: PlacePage,
    listed: Boolean,
    onList: () -> Unit,
) {
    val words = Studio.lexicon
    val state = page.hand.state
    Way(words.text(P68Words.LIST), listed, go = onList)
    if (listed || state.tier == PlaceTier.STILL || state.at.showing == Showing.PLAN) return
    Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space4)) {
        Turn(words.text(P68Words.TURN_LEFT), BACK) { page.turn(-EIGHTH) }
        Turn(words.text(P68Words.TURN_RIGHT)) { page.turn(EIGHTH) }
    }
}

private fun PlacePage.turn(degrees: Double) {
    val now = moves ?: return
    val look = now.sight.value.look
    now.go(now.view.value, look.copy(heading = look.heading + degrees))
}

@Composable
private fun Turn(
    said: String,
    rotated: Float = 0f,
    turn: () -> Unit,
) {
    Pressable(turn, description = said) {
        Icon(
            Icons.Chevron,
            null,
            Modifier
                .background(
                    Studio.colors.surface2,
                    Studio.shapes.pill,
                ).padding(Studio.dimens.space8)
                .rotate(rotated),
        )
    }
}

/** Whether somebody listens to this screen. Asked once when the place opens: nothing changes under his hands later. */
@Composable
internal fun listens(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    }
}
