package studio.engine.sitting

import studio.engine.paper.WrittenPaper
import studio.engine.paper.papers
import studio.engine.vm.Input
import studio.kernel.PlaceId
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A record is read in his files as well, evenings after its room is empty. It names there whom the room named, and nobody else. */
internal class RecordRoomTest {
    private val slipOfNell = Sitting.Answer("One", nell, Target.File(slip))
    private val exhibit =
        Round(
            move(Sitting.MoveKind.EXHIBIT).copy(answers = listOf(slipOfNell)),
            listOf(OptionDef("One", targets = listOf(Target.File(register)))),
        )
    private val rise = Op.Scene(PlaceId("hall"), listOf("All rise."))
    private val ops =
        listOf(
            rise,
            Op.Narrate(listOf("Chair: \"Sit down.\"")),
            Op.Ask(NOTHING),
            Op.Narrate(listOf("Chair: \"Enough.\"")),
            enter(direct),
            says(nell, "The slip was mine."),
            rise,
            Op.Narrate(listOf("Chair: \"Again.\"")),
            Op.Lock("End", true),
        )
    private val room =
        Room(
            ops,
            listOf(exhibit.ask()),
            sittings =
                mapOf(
                    "first" to
                        sitting(NOTHING, CHAT, listOf(exhibit.move.copy(at = line(ops.indexOf(Op.Ask(NOTHING)))))),
                    "second" to sitting(AGAIN, ops.lastIndex),
                ),
        ).apply { play(Input.Choose(NOTHING, NOTHING)) }

    private fun papers() = room.frame().papers(SittingBook(room.pack), room.title.files)

    private fun List<WrittenPaper>.room(id: String) = assertNotNull(single { it.id.value == "record.$id" }.room)

    /** She has laid down a slip and never said a word. On the way home she writes to him, and the old page still does not know her. */
    @Test
    fun whomHeMeetsAfterwardsStaysAFigureOnThePage() {
        val hers = papers().single { it.id.value == "record.first" }.lines.single { it.by == nell }
        assertEquals(listOf("P-1", null), listOf(hers.mark, hers.called))
        for (papers in listOf(papers(), room.end().papers(room.title))) {
            assertEquals(mapOf(chair to "Chair", ash to "Ash"), papers.room("first").called.toMap())
            assertEquals("Nell", papers.room("second").called[nell])
        }
    }

    /** While the room is full its page has the names that stand under the seats. */
    @Test
    fun aRunningRecordNamesWhomTheRoomNames() {
        val views = (NOTHING..room.world.seq).mapNotNull(room::view)
        assertEquals(setOf("first", "second"), views.map { it.id }.toSet())
        for (view in views) {
            val page = assertNotNull(view.record.room)
            assertEquals(view.called, page.called)
            assertEquals(view.seats, page.seats)
        }
    }

    private companion object {
        const val NOTHING = 0
        const val CHAT = 4
        const val AGAIN = 6
    }
}
