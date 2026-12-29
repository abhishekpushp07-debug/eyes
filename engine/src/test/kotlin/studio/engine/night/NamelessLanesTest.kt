package studio.engine.night

import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

/** A number tells nobody whose it is, whatever the writer has put into the book. */
internal class NamelessLanesTest {
    /** The writer gives the message a place. That says where it was written, and not by whom. */
    @Test
    fun aStatedMessageOfANumberStaysOnItsOwnLane() {
        val yard = PlaceId("yard")
        stated("guard", yard) { night ->
            night.keepLine()
            night.play(Input.SavePin(HIDDEN, night.seq(STOP, HIDDEN)))
            val board = night.board()
            assertEquals(listOf("Guard", "••••"), board.lanes.map { it.name })
            assertEquals(listOf(null), board.lanes.drop(ONE).map { it.contact })
            val fact = board.facts().single { it.source == Target.Message(HIDDEN, STOP) }
            assertEquals(board.lanes.last().id to yard, fact.lane to fact.place)
            assertEquals(emptyList(), board.clashes())
        }
    }

    /** A tip from a number about somebody else is a word about that person. */
    @Test
    fun whatANumberSaysAboutSomebodyElseStandsOnThatPersonsLane() =
        stated("desk", null) { night ->
            night.play(Input.SavePin(HIDDEN, night.seq(STOP, HIDDEN)))
            assertEquals("desk 20:50 Stop", night.lines())
        }

    /** Two numbers in one group are two people. */
    @Test
    fun twoNumbersInOneGroupHaveALaneEach() {
        val numbers = listOf("one", "two").map { Contact(ContactId(it), "+44 $it", kind = ContactKind.UNKNOWN_NUMBER) }
        val room = ThreadId("room")
        val members = nightCast.contacts.take(ONE).map { it.id } + numbers.map { it.id }
        val group = ThreadDef(room, "Room", ThreadKind.GROUP, "GROUP · Room", AppId("chat"), members)
        val pack = nightPack()
        val at = checkNotNull(pack.ops.firstNotNullOf { (it as? Op.Say)?.at })
        val said = numbers.map { Op.Say(it.id, Body.Text(it.name), at) }
        val ops = listOf(Op.Enter(OpContext.InThread(room))) + said + pack.ops
        val grown = with(pack) { EpisodePack(header, ops, interactions, pages, pins, places, assets, direction) }
        Night(grown, Cast(nightCast.contacts + numbers, nightCast.threads + group)).use { night ->
            night.focus(OpContext.InThread(room))
            numbers.forEach { night.play(Input.SavePin(room, night.seq(it.name, room))) }
            val board = night.board()
            assertEquals(listOf("••••", "••••"), board.lanes.map { it.name })
            assertEquals(board.lanes.map { it.id }, board.facts().map { it.lane })
            assertEquals(emptyList(), board.gaps())
        }
    }

    private fun stated(
        lane: String,
        place: PlaceId?,
        test: (Night) -> Unit,
    ) {
        val desk = nightTable.lanes.single { it.id.value == lane }.id
        val stop = nightTable.facts.last().copy(source = Target.Message(HIDDEN, STOP), lane = desk, place = place)
        val at = checkNotNull(nightPack().ops.firstNotNullOf { (it as? Op.Say)?.at })
        Night(nightPack(nightTable.copy(facts = nightTable.facts + stop.copy(at = at)))).use(test)
    }

    private companion object {
        const val STOP = "Stop"
    }
}
