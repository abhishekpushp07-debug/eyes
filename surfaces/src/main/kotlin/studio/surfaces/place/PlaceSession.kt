package studio.surfaces.place

import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.TapePoint

/** What stands on the screen: the room from a stand, the small model from outside, or the drawing. */
internal enum class Showing { ROOM, MODEL, PLAN }

/** Where he is: what he sees, the stand he took last and the level that is open. */
internal data class Whereabouts(
    val showing: Showing,
    val stand: String,
    val level: String,
    /** False while he has seen the place from outside only. Then [stand] is where he will be put, not where he was. */
    val been: Boolean = true,
)

/** One open place. It is small, holds names only, and is all that has to outlive a turned phone or a dead process. */
internal data class PlaceState(
    val tier: PlaceTier,
    val at: Whereabouts,
    val thing: String? = null,
    /** Null while the tape is put away, else no end, one held, or both read. */
    val tape: List<String>? = null,
    /** He has gone to a stand himself, if only to the one he was put on. An answer that nobody gave is none. */
    val stood: Boolean = false,
)

/** Every move in a place. A name the place does not have changes nothing, so no tier needs a rule of its own. */
internal class PlaceSession(
    private val place: PlaceRef,
) {
    private val stands = place.stands.associateBy { it.id }
    private val levels = place.floors.map { it.id }
    private val spots = place.things.spots.map(PlaceSpot::id)
    private val points = place.things.tape.map(TapePoint::id)

    /** With a model he sees the whole house first. Without one he is inside at once. */
    fun open(means: PlaceMeans): PlaceState {
        val first = place.stands.first()
        val tier = means.tier()
        val showing = tier.house(Showing.ROOM)
        return PlaceState(tier, Whereabouts(showing, first.id, first.eye.floor, been = showing == Showing.ROOM))
    }

    /** The same room once more: he is where he was, with an empty hand and in the best tier there is. */
    fun again(
        was: Whereabouts,
        means: PlaceMeans,
    ): PlaceState = restore(save(PlaceState(PlaceTier.FULL, was)), means)

    /** Things he has touched and the end of a tape come with him, so that he can measure from one stand to another. */
    fun go(
        state: PlaceState,
        stand: String,
    ): PlaceState {
        val level = stands[stand]?.eye?.floor ?: return state
        return state.copy(at = Whereabouts(Showing.ROOM, stand, level), stood = true)
    }

    fun show(
        state: PlaceState,
        showing: Showing,
    ): PlaceState =
        when (showing) {
            Showing.ROOM -> go(state, state.at.stand)
            Showing.MODEL -> state.copy(at = state.at.copy(showing = state.tier.house(Showing.PLAN)))
            Showing.PLAN -> state.copy(at = state.at.copy(showing = Showing.PLAN))
        }

    fun level(
        state: PlaceState,
        level: String,
    ): PlaceState = if (level in levels) state.copy(at = state.at.copy(level = level)) else state

    fun measure(
        state: PlaceState,
        on: Boolean,
    ): PlaceState = state.copy(tape = if (on) state.tape.orEmpty() else null)

    /**
     * A finger on [under], the one in front first. With the tape in his hand only its points count, otherwise only things;
     * a letter on the floor takes him there in both cases. Null when there is nothing for him: the screen says so.
     */
    fun touch(
        state: PlaceState,
        under: List<String>,
        ask: Ask?,
    ): PlaceState? {
        val taping = state.tape != null || ask == Ask.TAPE
        val wanted = if (taping) points else spots
        val name = under.firstOrNull { it in wanted || it in stands } ?: return null
        return when {
            name in stands -> go(state, name)
            taping -> state.copy(tape = state.tape.orEmpty().with(name))
            else -> state.copy(thing = name)
        }
    }

    /** What he would answer now. Where he stands is his answer to "from where", as soon as he has chosen it. */
    fun answer(
        state: PlaceState,
        ask: Ask,
    ): Target? {
        val names =
            when (ask) {
                Ask.TOUCH -> listOfNotNull(state.thing)
                Ask.STAND -> listOfNotNull(state.at.stand.takeIf { state.stood })
                Ask.TAPE -> state.tape.orEmpty()
            }
        return Places.answer(place, ask, names)
    }

    fun reading(state: PlaceState): Places.Reading? =
        state.tape?.takeIf { it.size == ENDS }?.let { (first, second) -> Places.reading(place, first, second) }

    /** The tier failed under him. He keeps his place, what he has touched and the end he holds. */
    fun fall(
        state: PlaceState,
        means: PlaceMeans,
    ): PlaceState {
        val below = PlaceTier.entries.getOrNull(state.tier.ordinal.inc()) ?: return state
        val tier = means.tier(below)
        return state.copy(tier = tier, at = state.at.copy(showing = tier.shown(state.at.showing)))
    }

    fun save(state: PlaceState): List<String> =
        with(state) {
            val names = listOf(tier.name, at.showing.name, at.stand, at.level, thing.orEmpty())
            names + listOf(tape != null, stood, at.been).map { "$it" } + tape.orEmpty()
        }

    /** What no longer fits is left out. The tier may be lower than before and never higher: nobody is moved while he looks. */
    fun restore(
        saved: List<String>,
        means: PlaceMeans,
    ): PlaceState {
        val fresh = open(means)
        // Before there was a BEEN a point of the tape lay there, or nothing. Such a state is not guessed at: he starts fresh.
        val been = saved.getOrNull(BEEN)?.toBooleanStrictOrNull() ?: return fresh
        val (tier, showing, stand, level, thing) = saved
        val top = PlaceTier.entries.find { it.name == tier } ?: return fresh
        val now = means.tier(top)
        val at =
            Whereabouts(
                showing = now.shown(Showing.entries.find { it.name == showing } ?: Showing.ROOM),
                stand = stand.takeIf { it in stands } ?: fresh.at.stand,
                level = level.takeIf { it in levels } ?: fresh.at.level,
                been = stand in stands && been,
            )
        val tape = saved.drop(TAPE_FROM).filter { it in points }.takeIf { saved[TAPING].toBoolean() }
        val stood = stand in stands && saved[STOOD].toBoolean()
        val state = PlaceState(now, at, thing.takeIf { it in spots }, tape, stood)
        return if (at.showing == Showing.ROOM) go(state, at.stand).copy(stood = stood) else state
    }

    private companion object {
        const val ENDS = 2
        const val TAPING = 5
        const val STOOD = 6
        const val BEEN = 7
        const val TAPE_FROM = 8

        /** The first touch holds, the second reads, a third starts again. The same point twice is let go. */
        fun List<String>.with(name: String): List<String> =
            when {
                size == ENDS -> listOf(name)
                name in this -> emptyList()
                else -> this + name
            }

        fun PlaceTier.house(otherwise: Showing) = if (this == PlaceTier.FULL) Showing.MODEL else otherwise

        fun PlaceTier.shown(was: Showing) = if (was == Showing.MODEL) house(Showing.PLAN) else was
    }
}
