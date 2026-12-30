package studio.surfaces.place

import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomThings
import studio.script.model.scene.SpotOpens
import studio.script.model.story.PlaceEntry
import studio.script.model.story.PlaceTable

internal val KEY = PinId("P05")
private val LETTER = PinId("P06")

/** Three things of the room lead somewhere: to a note, to the pin that the player holds and to one that he does not. */
internal fun opening(place: PlaceRef): PlaceRef {
    val links =
        mapOf(
            "crate" to SpotOpens.Note("Nailed shut"),
            "ledger" to SpotOpens.Pin(KEY),
            "lamp" to SpotOpens.Pin(LETTER),
        )
    val spots = place.things.spots.map { it.copy(opens = links[it.id]) }
    return PlaceRef(place.id, place.label, place.floors, place.stands, RoomThings(spots, place.things.tape))
}

/** Questions about one length in [place], with [more] written answers. The hatch is right, the crate is wrong, and a wrong one is asked again. */
internal fun measured(
    source: EpisodePack,
    place: PlaceRef,
    holds: Boolean = true,
    questions: Int = 1,
    more: List<OptionDef> = emptyList(),
): EpisodePack {
    fun option(
        label: String,
        result: ChoiceResult,
        thing: String,
    ): OptionDef {
        val length = checkNotNull(Places.answer(place, Ask.TAPE, listOf("$thing-a", "$thing-b")))
        return OptionDef(label, result = result, targets = listOf(length))
    }
    val options =
        listOf(option("The hatch", ChoiceResult.RIGHT, "hatch"), option("The crate", ChoiceResult.WRONG, "crate")) +
            more
    val asked = InteractionDef(Presentation.TOOL, "place", Resolution.RETRY, "How wide?", null, options)
    val ops = listOfNotNull(Op.Grant(KEY).takeIf { holds }) + List(questions, Op::Ask) + Op.Lock("End", true)
    val pins = listOf(PinDef(KEY, "A key", "It opens the store room"), PinDef(LETTER, "A letter", "Not yet read"))
    val pack = EpisodePack(source.header, ops, List(questions) { asked }, pins = pins)
    val table = PlaceTable.TABLE.run { mapOf(name to encode(PlaceTable(listOf(PlaceEntry(KEY, opening(place)))))) }
    return pack.withTables(emptyMap(), table)
}
