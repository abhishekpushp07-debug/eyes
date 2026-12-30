package studio.engine.sitting

import studio.engine.vm.Input
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Nothing that happens in the room is lost, though no clerk writes it down. */
@Suppress("MagicNumber") // Places on one small page.
internal class AsidesTest {
    private val after = listOf("Kit: \"Not here.\"", "Nell: \"That stamp.\" She almost laughs. \"It runs fast.\"")
    private val question =
        InteractionDef(
            Presentation.CARD,
            null,
            Resolution.COMMIT,
            "What do you show?",
            null,
            listOf(OptionDef("The slip", targets = listOf(Target.File(slip)), outcome = listOf(Op.Narrate(after)))),
        )
    private val next =
        InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "And now?", null, listOf(OptionDef("Go on")))
    private val ops =
        listOf(
            Op.Enter(OpContext.InScene),
            Op.Narrate(listOf("Before anybody rises.")),
            Op.Sys(SysEvent("event", mapOf("text" to "All rise")), at("10:00")),
            Op.Narrate(listOf("Rain on the glass. Chair: \"Sit, please.\"", "Nell: “I closed at six.”"), at("10:00")),
            Op.Narrate(listOf("Chair: \"And then?\"", "The sign says \"open\".")),
            Op.Ask(ASK),
            Op.Ask(NEXT),
            Op.Narrate(listOf("The bench rises")),
            Op.Lock("End", true),
        )
    private val sitting =
        sitting(FROM, UNTIL, listOf(Sitting.Move(line(ASK_AT), Sitting.MoveKind.EXHIBIT)))
    private val room = Room(ops, listOf(question, next), sittings = mapOf("first" to sitting))

    private fun Room.page(revealed: Int = world.seq): List<String> {
        val view = assertNotNull(view(revealed))
        val lines = view.record.lines.map { (if (it.mark == null) "" else "* ") + it.text }
        return (0..lines.size).flatMap { at ->
            listOfNotNull(lines.getOrNull(at - 1)) +
                view.asides.filter { it.after == at }.map { "(${it.words})" }
        }
    }

    private val opening =
        listOf(
            "(All rise)",
            "(Rain on the glass.)",
            "Sit, please.",
            "I closed at six.",
            "And then?",
            "(The sign says \"open\".)",
        )

    @Test
    fun whatIsNotSaidStandsWhereItHappened() {
        assertEquals(opening, room.page())
    }

    @Test
    fun whatAPaperBringsAboutComesAfterTheMark() = comesAfterTheMark(room)

    /** Some titles do not write under the talk what he has done. The paper and what it brings are one row. */
    @Test
    fun withoutARowOfItsOwnThePaperStillComesFirst() =
        comesAfterTheMark(Room(ops, listOf(question, next), sittings = mapOf("first" to sitting), showActions = false))

    private fun comesAfterTheMark(room: Room) {
        room.play(Input.Choose(ASK, 0))
        val page = room.page()
        assertEquals(opening, page.take(opening.size))
        assertEquals("* ", page[opening.size].take(2))
        val answer = listOf("(Kit: \"Not here.\")", "That stamp. It runs fast.", "(She almost laughs.)")
        assertEquals(answer, page.drop(opening.size + 1))
    }

    @Test
    fun nothingIsSeenBeforeItIsRevealed() {
        room.play(Input.Choose(ASK, 0))
        val whole = room.page().filter { it.startsWith("(") }
        val first = assertNotNull((0..room.world.seq).firstOrNull { room.view(it) != null })
        val steps = (first..room.world.seq).map { seen -> room.page(seen).filter { it.startsWith("(") } }
        for (step in steps) assertEquals(whole.take(step.size), step)
        assertEquals(listOf("(All rise)"), steps.first())
    }

    /** What is left between the words of a line and is no word itself is not written in pencil. */
    @Test
    fun aFullStopLeftOverIsNothingHeSaw() {
        val beats = listOf("Nell: \"I closed at six\".", "* * *", "Chair: \"And then?\" – Nell: \"Nothing.\"")
        val opening = ops.take(ASK_AT) + Op.Narrate(beats) + ops.drop(ASK_AT)
        val sitting = sitting(FROM, UNTIL.inc(), listOf(Sitting.Move(line(ASK_AT.inc()), Sitting.MoveKind.EXHIBIT)))
        val room = Room(opening, listOf(question, next), sittings = mapOf("first" to sitting))
        val asides = assertNotNull(room.view()).asides.map { it.words }
        assertEquals(listOf("All rise", "Rain on the glass.", "The sign says \"open\"."), asides)
    }

    private companion object {
        const val ASK = 0
        const val NEXT = 1
        const val FROM = 2
        const val ASK_AT = 5
        const val UNTIL = 7
    }
}
