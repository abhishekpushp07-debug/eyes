package studio.engine.sitting

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.PinState
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.story.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals

/** A seat may say no more than the record beside it, and nothing before its time. */
internal class SeatNamesTest {
    private val rise = Op.Scene(PlaceId("hall"), listOf("All rise."))
    private val end = Op.Lock("End", true)
    private val chat = listOf(enter(direct), says(nell, "I will be there."))
    private val veiled = tells("$ALIAS: \"You do not know me.\"")

    private fun tells(vararg beats: String) = Op.Narrate(beats.toList())

    /** What stands under the seat of [who] after every row of the sitting, each change once. */
    private fun names(
        room: Room,
        who: ContactId = nell,
        id: String = "first",
    ): List<String?> {
        val views = (NOTHING..room.world.seq).mapNotNull(room::view).filter { it.id == id }
        return views.map { it.called[who] }.fold(emptyList()) { all, name ->
            if (all.isNotEmpty() && all.last() == name) all else all + name
        }
    }

    /** The sitting holds everything from the hall on, except the end. */
    private fun room(
        before: List<Op>,
        vararg inside: Op,
    ): Room {
        val ops = before + rise + inside + end
        return Room(ops, sittings = mapOf("first" to sitting(before.size, ops.lastIndex)))
    }

    @Test
    fun whoeverHeHasNotMetIsAFigureUntilSheSpeaks() {
        val room = room(emptyList(), veiled, tells("Nell: \"But I know you.\""))
        assertEquals(listOf(null, ALIAS, "Nell"), names(room))
        assertEquals(listOf<String?>("Ash"), names(room, ash))
        assertEquals(listOf<String?>(null), names(room, chair))
    }

    @Test
    fun whoeverHeKnowsFromAChatHasHerNameFromTheStart() {
        val speaks = tells("Nell: \"I closed.\"")
        assertEquals(listOf<String?>("Nell"), names(room(chat, speaks)))
        assertEquals(
            listOf(null, "Nell"),
            names(room(emptyList(), tells("Rain."), enter(direct), says(nell, "Look at me."))),
        )
        val masked = listOf(enter(second), says(nell, "Do not call."))
        assertEquals(listOf(null, "Nell"), names(room(masked, tells("Rain."), speaks)))
    }

    /** He knows Nell from a chat. That she is the woman in grey is for the story to say. */
    @Test
    fun aNameTheScriptStillHidesIsNotUnderTheSeat() {
        assertEquals(listOf(null, ALIAS), names(room(chat, tells("Rain."), veiled)))
        val option = OptionDef("One", outcome = listOf(veiled))
        val ops = chat + rise + Op.Ask(NOTHING) + tells("Rain.") + end
        val question = Round(move(Sitting.MoveKind.QUESTION), listOf(option)).ask()
        assertEquals(
            listOf<String?>(null),
            names(
                Room(
                    ops,
                    listOf(question),
                    sittings =
                        mapOf("first" to sitting(chat.size, ops.lastIndex)),
                ),
            ),
        )
    }

    @Test
    fun aNumberIsWhatHisPhoneShows() {
        val ops = listOf(enter(number), says(caller, "Ask her."), rise, tells("Rain."), end)
        val sitting =
            sitting(PAIR, ops.lastIndex).let {
                it.copy(
                    seats =
                        it.seats + Sitting.Seat(caller, "Witness", Sitting.Side.WITNESS),
                )
            }
        assertEquals(listOf<String?>("••••"), names(Room(ops, sittings = mapOf("first" to sitting)), caller))
    }

    /** The pin tells whose number it is. What came from the number is still not called hers. */
    @Test
    fun aNumberHeCanNameLendsItsDotsToNobody() {
        val pin = PinId("P05")
        val carry =
            Carry(
                inventory =
                    Inventory(
                        persistentMapOf(pin to PinState(PAIR, "message(nell, 10:03, \"Ask her\")")),
                    ),
            )
        val voices = mapOf(caller.value to pin.value, pin.value to nell.value)
        val ops = listOf(enter(number), says(caller, "Ask her."), says(caller, "Now."), end)
        val sitting = sitting(PAIR.dec(), ops.lastIndex).copy(voices = voices)
        assertEquals(listOf<String?>(null), names(Room(ops, sittings = mapOf("first" to sitting), carry = carry)))
    }

    /** Whoever was heard in an earlier sitting is no stranger in the next one, but only under the name she had there. */
    @Test
    fun theNextSittingRemembersWhoSpokeInTheLast() {
        fun evening(first: Op): Room {
            val ops = listOf(rise, first, tells("They rise."), rise, tells("Rain."), end)
            val sittings = mapOf("first" to sitting(NOTHING, PAIR), "second" to sitting(PAIR.inc(), ops.lastIndex))
            return Room(ops, sittings = sittings)
        }
        val named = evening(tells("Nell: \"I closed.\""))
        assertEquals(listOf(null, "Nell"), names(named))
        assertEquals(listOf<String?>("Nell"), names(named, id = "second"))
        assertEquals(listOf<String?>(null), names(named, chair, "second"))
        val masked = evening(tells("Nell is late. $ALIAS: \"I closed.\""))
        assertEquals(listOf<String?>(null), names(masked, id = "second"))
    }

    @Test
    fun theLineAPaperWouldAnswerIsTheLastOfTheOtherSide() {
        val both = tells("Nell: \"I closed.\" Chair: \"Go on.\"")
        val room = room(emptyList(), tells("Chair: \"Sit down.\""), both, tells("Nell: \"At six.\""))
        val asked =
            (NOTHING..room.world.seq).mapNotNull(room::view).map { view ->
                view.asked?.let { view.record.lines[it].text }
            }
        assertEquals(listOf(null, "I closed.", "At six."), asked.distinct())
    }

    private companion object {
        const val NOTHING = 0
        const val PAIR = 2
    }
}
