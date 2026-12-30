package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.DrawScope
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.kept
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.render.scene3d.api.PlaceSight
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomPoint
import studio.ui.kit.Studio
import studio.ui.phone.plan.PlanLayout

private const val NONE = 0

/** One open place in the hand of a player: where he is, what he touched, his tape and what he kept. */
@Stable
internal class OpenPlace(
    val place: PlaceRef,
    /** Null when he only looks around. */
    val ask: Ask?,
    start: PlaceState,
    kept: TapeShelf = TapeShelf(),
) {
    private val session = PlaceSession(place)

    /** Who is asked for a length has the tape in his hand already. */
    var state: PlaceState by mutableStateOf(if (ask == Ask.TAPE) session.measure(start, true) else start)
    var shelf: TapeShelf by mutableStateOf(kept)

    /** How often a finger found nothing since he last found something or went elsewhere. */
    var misses: Int by mutableIntStateOf(NONE)
        private set

    /** The slip of the thing lies open. It goes with a look elsewhere and with the tape, or it would hide what is there. */
    var reads: Boolean by mutableStateOf(false)
    val tape: Tape by derivedStateOf { place.tape(state.tape.orEmpty(), shelf.carried) }

    /** From outside or over the plan he stands nowhere. */
    val answer: Target? by derivedStateOf {
        ask?.takeUnless { it == Ask.STAND && state.at.showing != Showing.ROOM }?.let { session.answer(state, it) }
    }

    private var save: ((name: PinId, on: Boolean) -> Unit)? = null

    /** What lies in his save now, and the way into it. Without a save only this page knows what he keeps. */
    fun keeps(
        names: List<PinId>,
        full: Boolean,
        save: (name: PinId, on: Boolean) -> Unit,
    ) {
        this.save = save
        shelf = shelf.holding(names, full)
    }

    /** The page follows his finger at once. What he keeps or lets go goes into his save, and that one is right in the end. */
    fun put(next: TapeShelf) {
        val before = shelf.names
        shelf = next
        (next.names - before).forEach { save?.invoke(it, true) }
        (before - next.names).forEach { save?.invoke(it, false) }
    }

    fun measure(on: Boolean) {
        reads = false
        state = session.measure(state, on)
    }

    fun touch(names: List<String>) {
        val next = session.touch(state, names, ask)
        reads = next != null && next.tape == null && next.at == state.at
        if (next == null) misses++ else found(next)
    }

    fun change(next: PlaceState) {
        if (next.at != state.at) reads = false
        found(next)
    }

    private fun found(next: PlaceState) {
        state = next
        misses = NONE
    }

    /** The ring is drawn only where the thing is seen. The tape leads also to an end behind a wall. */
    fun marks(number: String): PlaceMarks {
        val chosen =
            place.things.spots
                .find { it.id == state.thing }
                ?.takeIf { place.shows(it.id, it.at, state.at) }
        return PlaceMarks(chosen?.let { place.point(it.at) }, tape.ends.map { place.point(it.at) }, number, tape.laid)
    }

    companion object {
        /** Names only. What a later version of the place no longer has is left out when it is read again. */
        fun saver(
            place: PlaceRef,
            ask: Ask?,
            means: PlaceMeans,
        ): Saver<OpenPlace, Any> =
            listSaver(
                save = { open ->
                    val names = open.shelf.names.map(PinId::value)
                    listOf(
                        ArrayList(open.session.save(open.state)),
                        ArrayList(names),
                        open.shelf.carried?.value,
                        open.reads,
                    )
                },
                restore = { (state, names, carried, reads) ->
                    val kept = names.texts().map(::PinId).filter { Places.kept(place, it) != null }
                    val shelf = TapeShelf(kept, kept.find { it.value == carried })
                    OpenPlace(place, ask, PlaceSession(place).restore(state.texts(), means), shelf)
                        .also { it.reads = reads == true }
                },
            )

        private fun Any?.texts(): List<String> = (this as? List<*>).orEmpty().filterIsInstance<String>()
    }
}

/** In the room it is what the pictures of the stand show. From outside a floor above the open one is away. */
internal fun PlaceRef.shows(
    name: String,
    point: RoomPoint,
    at: Whereabouts,
): Boolean {
    if (at.showing != Showing.ROOM) return baseOf(point.floor) <= baseOf(at.level)
    val seen = stands.find { it.id == at.stand }?.pictures ?: return true
    return listOfNotNull(seen.still, seen.round).any { picture -> picture.regions.any { it.id == name } }
}

private fun PlaceRef.baseOf(floor: String): Int = floors.find { it.id == floor }?.frame?.base ?: NONE

@Composable
internal fun rememberOpenPlace(
    place: PlaceRef,
    ask: Ask?,
    means: PlaceMeans,
    memory: PlaceMemory,
): OpenPlace {
    val open =
        rememberSaveable(place.id.value, ask, saver = OpenPlace.saver(place, ask, means)) {
            memory.open(place, ask, means)
        }
    DisposableEffect(open, memory) { onDispose { memory.leave(open) } }
    return open
}

@Composable
internal fun rememberPlaceHand(open: OpenPlace): PlaceHand {
    val words = Studio.lexicon
    val pen = rememberMarkPen()
    return remember(open, words, pen) { DrawnHand(open, words, pen) }
}

/** What the page draws on and touches with. */
@Stable
private class DrawnHand(
    private val open: OpenPlace,
    words: Lexicon,
    private val pen: MarkPen,
) : PlaceHand {
    private val number by derivedStateOf { open.tape.number(words) }
    private val marks by derivedStateOf { open.marks(number) }
    override val state: PlaceState get() = open.state
    override val near by derivedStateOf {
        marks.run { laid?.let { old -> tape + old.end(tape.first(), tape.last()) }.orEmpty() }
    }

    override fun change(state: PlaceState): Unit = open.change(state)

    override fun touch(names: List<String>): Unit = open.touch(names)

    override fun DrawScope.over(sight: PlaceSight): Unit = marks(marks, sight, pen)

    override fun DrawScope.over(layout: PlanLayout): Unit = tape(open.tape, layout, number, pen)
}
