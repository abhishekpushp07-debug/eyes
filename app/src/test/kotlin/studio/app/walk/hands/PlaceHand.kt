package studio.app.walk.hands

import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.button
import studio.app.walk.find
import studio.kernel.AssetId
import studio.script.model.LexKeys
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.story.placeEntries
import studio.script.model.words.P68Words

/**
 * Answers in a room by the names in its list, as somebody does who does not see it or cannot aim: a thing, a stand, or the
 * two ends of a length. What cannot be seen from where he stands he looks for from the next stand.
 */
internal object PlaceHand : Hand {
    override val answers = setOf("place")

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        // After a wrong answer he is still in the room.
        if (glass.button(asked.words.text(LexKeys.DECISION_CONFIRM)) == null) glass.openTool(asked)
        val target = asked.targets.first()
        val ends = (target as? SetOf)?.items?.toList() ?: listOf(target)
        for (end in ends) glass.choose(asked, end as? Target.Hotspot ?: throw Lost("A room is not answered with $end"))
        glass.confirm(asked)
    }

    private fun Glass.choose(
        asked: Asked,
        end: Target.Hotspot,
    ) {
        val room = asked.room(end.asset)
        val stand = room.stands.find { it.id == end.region }
        if (stand != null) return go(stand.label)
        val name =
            (room.things.spots.map { it.id to it.label } + room.things.tape.map { it.id to it.label })
                .toMap()[end.region] ?: throw Lost("The room has no \"${end.region}\"")
        val list = asked.words.text(P68Words.LIST)
        if (await("the list of the room") { button(list) }.selected != true) press(await(list) { button(list) })
        pause(OPENING)
        val row = row(name) ?: room.stands.firstNotNullOfOrNull { go(it.label).let { row(name) } }
        press(row ?: throw Lost("\"$name\" stands in no list of the room"))
        pause(OPENING)
    }

    private fun Asked.room(id: AssetId): PlaceRef =
        pack.placeEntries()[id]?.place ?: throw Lost("No room $id in this evening")

    /** The button of a stand shows what stands before the comma of its name. */
    private fun Glass.go(stand: String) {
        press(await("the stand \"$stand\"") { shown.firstOrNull { it.isStand(stand) } })
        pause(OPENING)
    }

    private fun Seen.isStand(name: String) = Can.PRESS in can && (says(name) || says(name.substringBefore(',')))

    /** "Left, near: 3, Crate" is the row of the crate. */
    private fun Glass.row(name: String): Seen? {
        val ends = Regex("""(.*: )?(\d+, )?${Regex.escape(name)}""")
        return try {
            find(name) { Can.PRESS in it.can && it.words.any(ends::matches) }
        } catch (_: Lost) {
            null
        }
    }
}
