package studio.engine.place

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.visiblePins
import studio.engine.session.SessionState
import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.RoomThings
import studio.script.model.scene.SpotOpens
import studio.script.model.scene.StandingPoint
import studio.script.model.story.PlaceEntry
import studio.script.model.story.placeEntries
import java.lang.ref.WeakReference

/**
 * What a place shows to this player, and how a finger answers in it. The model, the round, the still, the plan and
 * the screen reader all come here with names, so none of them can give another answer than the others.
 */
public object Places {
    /** What the hand does for a question. It says nothing about which answer is right. */
    public enum class Ask { TOUCH, STAND, TAPE }

    public data class Question(
        val interaction: Int,
        val ask: Ask,
    )

    /** What the tape reads. The ends stand in the order of the place, whichever was touched first. */
    public data class Reading(
        val from: String,
        val to: String,
        val centimetres: Int,
    )

    /** What the player reads in the place when he touches a thing. With a [file] there is more to read elsewhere. */
    public data class Slip(
        val title: String?,
        val text: String?,
        val file: AssetId? = null,
    )

    /** An episode never changes while it plays, so its table is read once and every frame gets the same instances. */
    private class Table(
        pack: EpisodePack,
    ) {
        private val owner = WeakReference(pack)
        val entries = pack.placeEntries()
        val closed = entries.mapValues { (_, entry) -> entry.place.withoutLinks() }

        fun of(pack: EpisodePack): Boolean = owner.get() === pack
    }

    @Volatile
    private var last: Table? = null

    private fun table(state: SessionState): Table? {
        val pack = state.view.pack ?: return null
        return last?.takeIf { it.of(pack) } ?: Table(pack).also { last = it }
    }

    /** The places whose pin the player holds. A thing in them keeps silent about what it opens: see [opens]. */
    public fun held(state: SessionState): PersistentList<PlaceRef> {
        val table = table(state) ?: return persistentListOf()
        val pins = state.visiblePins().held
        return table.entries
            .filterValues { it.pin in pins }
            .keys
            .map(table.closed::getValue)
            .toPersistentList()
    }

    /** The open question, when it can be answered in this place and the player holds the place. */
    public fun question(
        state: SessionState,
        place: PlaceRef,
    ): Question? {
        if (state.decisionContext == null) return null
        val own = entry(state, place)?.place ?: return null
        val prompt = state.interaction?.takeIf { it.present == Presentation.TOOL } ?: return null
        val asked =
            state.view.pack
                ?.interactions
                ?.getOrNull(prompt.index) ?: return null
        // All options count, the tried ones too. The form must not change when a wrong answer falls away.
        val ask = asked.options.flatMap { it.targets }.firstNotNullOfOrNull { asking(own, it) } ?: return null
        return Question(prompt.index, ask)
    }

    /** What a thing opens for this player now. A pin he does not hold or a file he has not seen opens nothing. */
    public fun opens(
        state: SessionState,
        place: PlaceRef,
        spot: String,
        files: FileDirectory? = null,
    ): SpotOpens? {
        val thing =
            entry(state, place)
                ?.place
                ?.things
                ?.spots
                ?.find { it.id == spot }
        return when (val link = thing?.opens) {
            is SpotOpens.Pin -> link.takeIf { it.id in state.visiblePins().held }
            is SpotOpens.File -> link.takeIf { files?.files.orEmpty().any { file -> file.id == it.id } }
            is SpotOpens.Note, null -> link
        }
    }

    /** Null unless both are different points of the tape. */
    public fun reading(
        place: PlaceRef,
        first: String,
        second: String,
    ): Reading? {
        val ends = place.things.tape.filter { it.id == first || it.id == second }
        if (ends.size != PAIR) return null
        val (from, to) = ends
        return Reading(from.id, to.id, place.distance(from.at, to.at))
    }

    /** The one way from names to what is answered; null when the names do not fit what is asked. */
    public fun answer(
        place: PlaceRef,
        ask: Ask,
        names: List<String>,
    ): Target? =
        when (ask) {
            Ask.TOUCH -> names.singleOrNull()?.takeIf { it in place.things.spots.map(PlaceSpot::id) }?.let(place::spot)
            Ask.STAND -> names.singleOrNull()?.takeIf { it in place.stands.map(StandingPoint::id) }?.let(place::spot)
            Ask.TAPE -> names.takeIf { it.size == PAIR }?.let { (a, b) -> reading(place, a, b) }?.let(place::ends)
        }

    /** True for what can be answered now in a place he holds. An offered answer is held to the same as his finger. */
    internal fun takes(
        state: SessionState,
        target: Target,
    ): Boolean = held(state).any { place -> question(state, place)?.ask?.let { it == asking(place, target) } == true }

    /** The other way round: what would have to be done in [place] to give this target. */
    private fun asking(
        place: PlaceRef,
        target: Target,
    ): Ask? = target.names(place)?.let { names -> Ask.entries.find { answer(place, it, names) == target } }

    private fun entry(
        state: SessionState,
        place: PlaceRef,
    ): PlaceEntry? = table(state)?.entries?.get(place.id)?.takeIf { it.pin in state.visiblePins().held }
}

private const val PAIR = 2

private fun PlaceRef.spot(name: String) = Target.Hotspot(id, name)

/** Two ends without an order: whoever starts at the other one has measured the same. */
private fun PlaceRef.ends(reading: Places.Reading): Target = SetOf(setOf(spot(reading.from), spot(reading.to)))

internal fun Target.names(place: PlaceRef): List<String>? {
    val items = if (this is SetOf) items else listOf(this)
    return items.map { (it as? Target.Hotspot)?.takeIf { spot -> spot.asset == place.id }?.region ?: return null }
}

private fun PlaceRef.withoutLinks(): PlaceRef =
    PlaceRef(id, label, floors, stands, RoomThings(things.spots.map { it.copy(opens = null) }, things.tape))
