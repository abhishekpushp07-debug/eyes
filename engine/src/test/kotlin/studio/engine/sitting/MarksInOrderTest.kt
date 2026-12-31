package studio.engine.sitting

import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind
import studio.script.model.story.Sitting.Side
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Which line a mark belongs to, whose it is and what comes first when several things are done at one moment. */
internal class MarksInOrderTest {
    private val line = Target.Line(register, ONE)
    private val paper = laid()

    private fun laid(
        vararg outcome: Op,
        result: ChoiceResult = ChoiceResult.RIGHT,
    ) = OptionDef("Slip", result = result, targets = listOf(Target.File(slip)), outcome = outcome.toList())

    private fun Room.answer(
        ask: Int,
        option: Int = FIRST,
    ) = apply { play(Input.Choose(ask, option)) }

    private fun exhibit(
        vararg options: OptionDef,
        answers: List<Sitting.Answer> = emptyList(),
    ) = Round(move(MoveKind.EXHIBIT).copy(strikes = listOf("Line"), answers = answers), options.toList())

    /** What stands behind "put to" had been said before he laid the paper down, by whoever sits on the other side. */
    @Test
    fun aPaperIsPutToTheLastThingTheOtherSideHadSaid() {
        val table = exhibit(laid(says(nell, "Not mine.")))
        for (side in listOf(Side.THEIRS, Side.WITNESS)) {
            val room = hearing(table) { if (it.who == nell) it.copy(side = side) else it }
            assertEquals(listOf("D-1|Slip \u00b7 put to \u201cNobody came.\u201d"), room.answer(FIRST).marks(), "$side")
        }
    }

    /** The bench spoke last. What he has struck is still what she said. */
    @Test
    fun theBenchIsNeverStruck() {
        val room = hearing(exhibit(OptionDef("Line", targets = listOf(line))), before = listOf(says(chair, "Go on.")))
        val lines = assertNotNull(room.answer(FIRST).view()).record.lines
        assertEquals(listOf("Nobody came."), lines.filter { it.struck }.map { it.text })
    }

    /** The table stays open while he is asked something else. */
    @Test
    fun whatHeDoesFirstIsOnTheRecordFirst() {
        val window = exhibit(paper).copy(resolution = Resolution.OPTIONAL)
        val pass = Round(move(MoveKind.QUESTION), listOf(OptionDef("Pass")))
        val room = hearing(window, pass, pass).answer(ONE)
        val before = room.world.seq
        room.answer(FIRST)
        assertEquals(listOf("|Pass"), room.marks(before.dec()))
        assertEquals(
            listOf("|Pass", "D-1"),
            room.marks().map { if (it.startsWith("D")) it.substringBefore('|') else it },
        )
    }

    /** He tried one paper and then the time ran out. */
    @Test
    fun aSilenceStandsBehindWhatHeHadTried() {
        val wrong = laid(says(nell, "Not mine."), result = ChoiceResult.WRONG)
        val note = mapOf("deadline" to JsonPrimitive(SECONDS))
        val room =
            hearing(
                exhibit(
                    wrong,
                    OptionDef("Line", targets = listOf(line)),
                ).copy(note = note, resolution = Resolution.RETRY),
            )
        room.answer(FIRST).play(Input.Timeout(FIRST))
        assertEquals(listOf("D-1", ""), room.marks().map { it.substringBefore('|') })
        val lines = assertNotNull(room.view()).record.lines
        val before = lines[lines.indexOfLast { it.mark != null }.dec()]
        assertEquals("Not mine.", before.text, "she had answered him first")
    }

    @Test
    fun whatHeSaysAloudIsMarkedWhereHeSaysItAndNotBefore() {
        fun asks(vararg outcome: Op) =
            hearing(
                Round(
                    move(MoveKind.QUESTION),
                    listOf(OptionDef("Ask", say = "Why eight?", outcome = outcome.toList())),
                ),
            )

        val spoken = asks(says(ash, "Why eight?"))
        val before = spoken.world.seq
        assertEquals(emptyList(), spoken.answer(FIRST).marks(before))
        assertEquals(listOf("|Why eight?"), spoken.marks(before.inc()))
        val together = asks(Op.Narrate(listOf("Nell: \u201cWell?\u201d", "Ash: \u201cWhy eight?\u201d")))
        assertEquals(listOf("|Why eight?"), together.answer(FIRST).marks())
        assertEquals(listOf("|Why eight?"), asks().answer(FIRST).marks(), "nobody wrote it out")
    }

    /** Nobody says a word to it and the title does not show what he chose: both papers fall at one moment, his first. */
    @Test
    fun theirPaperLiesBehindHisAndHasItsOwnName() {
        val answers = { by: ContactId -> listOf(Sitting.Answer("Slip", by, line)) }
        val theirs = hearing(exhibit(paper, answers = answers(nell)), showActions = false).answer(FIRST)
        assertEquals(listOf("D-1", "P-1"), theirs.marks().map { it.substringBefore('|') })
        assertTrue(assertNotNull(theirs.view()).record.lines.none { it.struck }, "only one answer strikes")
        val unknown = assertNotNull(hearing(exhibit(paper, answers = answers(caller))).answer(FIRST).view())
        assertEquals(
            null to "\u2022\u2022\u2022\u2022",
            unknown.record.lines.last { it.mark != null }.run {
                by to
                    called
            },
        )
    }

    /** It answers one thing that he can lay down, and nothing else. */
    @Test
    fun theirPaperComesOnlyAfterWhatItAnswers() {
        val answers = listOf(Sitting.Answer("Slip", nell, line))
        val book = OptionDef("Book", targets = listOf(Target.File(register)))
        val marks =
            listOf(FIRST, ONE).map { option ->
                val room = hearing(exhibit(book, paper, answers = answers), showActions = false)
                room.answer(FIRST, option).marks().map { it.substringBefore('|') }
            }
        assertEquals(listOf(listOf("D-1"), listOf("D-1", "P-1")), marks)
    }

    @Test
    fun aMarkHasTheMinuteAtWhichItFell() {
        val bell = Op.Sys(SysEvent("event", mapOf("text" to "A bell")), at("10:05"))
        val room = hearing(exhibit(paper), before = listOf(bell)).answer(FIRST)
        assertEquals(
            at("10:05"),
            assertNotNull(room.view())
                .record.lines
                .single { it.mark != null }
                .at,
        )
    }

    /** Any two of three will do, and one thing is a number and no paper. */
    @Test
    fun onlyPapersAreCountedAndNotMoreThanWereAskedFor() {
        val three = setOf(line, Target.File(slip), Target.Message(desk, "Nobody came"))
        val two = OptionDef("Two", targets = listOf(SetOf(three, enough = TWO)))
        val chain = hearing(Round(move(MoveKind.CHAIN), listOf(two))).answer(FIRST)
        assertEquals(listOf("D-1", "D-2"), assertNotNull(chain.view()).exhibits.map { it.mark })
        val number = hearing(exhibit(OptionDef("Count", targets = listOf(Target.Pick(FIRST))))).answer(FIRST)
        assertEquals(listOf("|Count"), number.marks())
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
        const val SECONDS = 12
    }
}
