package studio.engine.sitting

import kotlinx.serialization.json.JsonPrimitive
import studio.engine.paper.WrittenPaper
import studio.engine.vm.Input
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class RecordMarksTest {
    private val second = Target.Line(register, TOP.inc())
    private val exhibit =
        Round(
            move(MoveKind.EXHIBIT).copy(
                strikes = listOf("One"),
                answers = listOf(Sitting.Answer("One", nell, Target.File(slip))),
            ),
            listOf(
                OptionDef(
                    "One",
                    targets = listOf(Target.Against(closed, second)),
                    outcome = listOf(says(nell, "Not that page.", "10:03")),
                ),
                OptionDef("Two", targets = listOf(Target.File(slip))),
            ),
        )
    private val question =
        Round(
            move(MoveKind.QUESTION),
            listOf(OptionDef("Ask", say = "Why eight?", outcome = listOf(says(ash, "Why eight?"))), OptionDef("Pass")),
        )
    private val objection = Round(move(MoveKind.OBJECTION), listOf(OptionDef("Object"), OptionDef("Wait")))
    private val plea =
        Round(move(MoveKind.PLEA), listOf(OptionDef("Ask for the slip", targets = listOf(Target.File(slip)))))
    private val proofs = setOf(Target.Line(register, TOP), Phrase(Target.Message(desk, "Nobody came"), "Nobody"))
    private val chain =
        Round(move(MoveKind.CHAIN), listOf(OptionDef("Both", targets = listOf(Target.Against(closed, SetOf(proofs))))))

    @Test
    fun everyAnswerIsOneMarkInOrder() {
        val room = hearing(exhibit, question, objection, plea, chain)
        room.play(Input.Submit(FIRST, Target.Against(closed, second)))
        for (ask in OTHER..room.pack.interactions.lastIndex) room.play(Input.Choose(ask, FIRST))
        val marks =
            listOf(
                "D-1|Register, “Closed at eight” · put to “I closed at six.”",
                "P-1|Slip",
                "|Why eight?",
                "|Objection",
                "|Slip",
                "D-1 + D-2|Register, “Opened at nine”; desk, “Nobody” · put to “I closed at six.”",
            )
        assertEquals(marks, room.marks())
        val view = assertNotNull(room.view())
        assertEquals(listOf("D-1", "P-1", "D-2"), view.exhibits.map { it.mark })
        assertEquals(listOf("Register", "Slip", "desk, “Nobody came.”"), view.exhibits.map { it.label })
        assertEquals(ONCE, view.record.lines.count { it.text == "Why eight?" })
    }

    @Test
    fun theStampFallsFirstThenTheRoomThenTheStrike() {
        val room = hearing(exhibit)
        val asked = room.world.seq
        assertTrue(room.marks().isEmpty())
        room.play(Input.Choose(FIRST, FIRST))
        assertEquals(listOf("D-1"), room.marks(asked).map { it.substringBefore('|') })
        assertTrue(assertNotNull(room.view(asked)).record.lines.none { it.struck })
        val heard = assertNotNull(room.view(room.world.seq.dec())).record.lines
        assertEquals(listOf("Nobody came."), heard.filter { it.struck }.map { it.text })
        assertEquals(listOf(null, null, "D-1", null, "P-1"), heard.map { it.mark })
        assertEquals("Not that page.", heard[heard.lastIndex.dec()].text)
    }

    /** The bench speaks last, before the ruling and after it. What is struck is what the other side has said. */
    @Test
    fun noWordOfTheBenchIsStruck() {
        val room = hearing(exhibit, before = listOf(says(chair, "Let us see.", "10:03")))
        room.play(Input.Choose(FIRST, FIRST))
        val struck = assertNotNull(room.view()).record.lines.filter { it.struck }
        assertEquals(listOf("Nobody came."), struck.map { it.text })
    }

    @Test
    fun aClaimStandsInTheVeryWordsAndNotInWordsLikeThem() {
        val line = WrittenPaper.Line("उसके पिता ने ₹500  दिए")
        for (words in listOf("पिता", "₹500 दिए")) assertTrue(line.holds(words), words)
        for (words in listOf("पति", "$500", "500 $", " ")) assertFalse(line.holds(words), words)
    }

    @Test
    fun aPaperLaidDownWithWordsStandsBeforeThem() {
        val aloud =
            OptionDef(
                "Look",
                say = "Look at the hour.",
                targets = listOf(second),
                outcome = listOf(says(ash, "Look at the hour.")),
            )
        val room = hearing(Round(move(MoveKind.EXHIBIT), listOf(aloud)))
        room.play(Input.Choose(FIRST, FIRST))
        val lines = assertNotNull(room.view()).record.lines.map { it.mark to it.text }
        assertEquals("D-1", lines[lines.indexOf(null to "Look at the hour.").dec()].first)
    }

    @Test
    fun anAnswerThatIsAheadOfTheScreenIsNotOnTheRecord() {
        val room = hearing(exhibit)
        val asked = room.world.seq
        room.play(Input.Choose(FIRST, FIRST))
        assertTrue(room.marks(asked.dec()).isEmpty())
        assertTrue(assertNotNull(room.view(asked.dec())).exhibits.isEmpty())
    }

    @Test
    fun silenceIsAMarkToo() {
        val pass = { room: Room -> room.play(Input.Timeout(FIRST)) }
        assertEquals(listOf("|No objection"), hearing(objection.copy(note = deadline())).also(pass).marks())
        assertEquals(listOf("|No objection"), hearing(objection.copy(note = deadline(OTHER))).also(pass).marks())
        assertEquals(listOf("|No answer"), hearing(question.copy(note = deadline())).also(pass).marks())
        val nothingLaidDown = assertNotNull(hearing(exhibit.copy(note = deadline())).also(pass).view())
        assertEquals(listOf(null, null, "", null), nothingLaidDown.record.lines.map { it.mark })
        assertTrue(nothingLaidDown.record.lines.none { it.struck })
        assertEquals(
            listOf("|No objection"),
            hearing(objection.copy(note = deadline(OTHER)))
                .also {
                    it.play(Input.Choose(FIRST, OTHER))
                }.marks(),
        )
    }

    /** "Say nothing" is what the player reads. Nobody in the room hears it. */
    @Test
    fun anOptionThatIsNoWordIsNotWrittenAsOne() {
        val quiet =
            Round(
                move(MoveKind.QUESTION).copy(silent = listOf("Say")),
                listOf(OptionDef("Who?"), OptionDef("Say nothing")),
            )
        val marks = listOf(FIRST, OTHER).map { hearing(quiet).apply { play(Input.Choose(FIRST, it)) }.marks() }
        assertEquals(listOf(listOf("|Who?"), listOf("|No answer")), marks)
        val table =
            exhibit.copy(
                move = move(MoveKind.EXHIBIT).copy(silent = listOf("Nothing")),
                options = exhibit.options + OptionDef("Nothing yet"),
            )
        assertEquals(listOf("|No answer"), hearing(table).apply { play(Input.Choose(FIRST, OTHER.inc())) }.marks())
    }

    @Test
    fun aQuestionAnsweredTwiceHasTwoMarksAndOnePaperOneNumber() {
        val lines =
            (TOP..TOP.inc()).map {
                OptionDef("Line $it", targets = listOf(Target.Line(register, it)), result = ChoiceResult.WRONG)
            }
        val room = hearing(Round(move(MoveKind.EXHIBIT), lines, resolution = Resolution.RETRY))
        room.play(Input.Choose(FIRST, FIRST))
        room.play(Input.Choose(FIRST, OTHER))
        val put = "put to “Nobody came.”"
        assertEquals(
            listOf("D-1|Register, “Opened at nine” · $put", "D-1|Register, “Closed at eight” · $put"),
            room.marks(),
        )
    }

    /** The first witness of a side may be its "K1". Two papers under one number would be one paper in every line about them. */
    @Test
    fun aSideWhoseMarkEndsInADigitCountsItsPapersToo() {
        val room = hearing(exhibit, chain) { if (it.who == ash) it.copy(mark = "K1") else it }
        room.play(Input.Submit(FIRST, Target.Against(closed, second)))
        room.play(Input.Choose(OTHER, FIRST))
        assertEquals(listOf("K11", "P-1", "K12"), assertNotNull(room.view()).exhibits.map { it.mark })
        assertEquals("K11 + K12", room.marks().last().substringBefore('|'))
    }

    @Test
    fun whatAnAnswerWasWorthIsNotOnTheRecord() {
        val results = ChoiceResult.entries
        val same = results.map { OptionDef("Paper", targets = listOf(Target.File(slip)), result = it) }
        val marks =
            results.indices.map {
                hearing(Round(move(MoveKind.EXHIBIT), same))
                    .also { room ->
                        room.play(Input.Choose(FIRST, it))
                    }.marks()
            }
        assertEquals(setOf(listOf("D-1|Slip · put to “Nobody came.”")), marks.toSet())
    }

    @Test
    fun whichOfSeveralPapersHeLaidDownIsRemembered() {
        val either = OptionDef("Either", targets = listOf(Target.File(slip), second))
        val room =
            hearing(
                Round(
                    move(MoveKind.EXHIBIT),
                    listOf(OptionDef("None", targets = listOf(Target.Line(register, TOP))), either),
                ),
            )
        room.play(Input.Submit(FIRST, second))
        assertEquals(listOf("D-1|Register, “Closed at eight” · put to “Nobody came.”"), room.marks())
    }

    @Test
    fun aVoiceNoteIsNamedAndItsTranscriptIsNot() {
        val note = Op.Say(nell, Body.Media("voice", seconds = SECONDS, transcript = "a hidden word"))
        val shown = listOf(OptionDef("Note", targets = listOf(Target.Message(desk, "a hidden word"))))
        val room = hearing(Round(move(MoveKind.EXHIBIT), shown), before = listOf(note))
        room.play(Input.Choose(FIRST, FIRST))
        assertEquals(listOf("D-1|desk, “Voice note 0:12” · put to “Voice note 0:12”"), room.marks())
    }

    @Test
    fun aPaperWithoutADirectoryHasNoNameAndNoId() {
        val room = hearing(exhibit)
        room.play(Input.Choose(FIRST, OTHER))
        val view = assertNotNull(SittingBook(room.pack).open(room.frame(), null)).view
        assertEquals(
            "A paper · put to “Nobody came.”",
            view.record.lines
                .single { it.mark == "D-1" }
                .text,
        )
    }

    /** Between two lines of a Hindi story nothing is written in English, and the title still has the last word. */
    @Test
    fun theClerkWritesInTheLanguageOfTheTitle() {
        val passed = hearing(objection.copy(note = deadline())).also { it.play(Input.Timeout(FIRST)) }
        val laid = hearing(exhibit).also { it.play(Input.Choose(FIRST, OTHER)) }

        fun Room.written(language: String) =
            assertNotNull(SittingBook(pack, language).open(frame(), title.files)).view.record.lines.mapNotNull { line ->
                line.text.takeIf { line.mark != null }
            }
        assertEquals(listOf("No objection"), passed.written("en"))
        assertNotEquals(passed.written("hi"), passed.written("hi-Latn"))
        val hindi = (passed.written("hi") + laid.written("hi")).joinToString()
        assertTrue(
            "objection" !in hindi && "put to" !in hindi && "\u0906\u092A\u0924\u094D\u0924\u093F" in hindi,
            hindi,
        )
    }

    /** The screen offers "Let it pass" with it, and must not guess. */
    @Test
    fun theMoveSaysWhichOptionIsTheSilence() {
        val moves = listOf(deadline(OTHER), deadline()).map { hearing(objection.copy(note = it)).view()?.move }
        assertEquals(listOf(OTHER, null), moves.map { assertNotNull(it).silence })
    }

    private fun deadline(pass: Int? = null) =
        listOfNotNull("deadline" to JsonPrimitive(SECONDS), pass?.let { "onTimeout" to JsonPrimitive(it) }).toMap()

    private companion object {
        const val FIRST = 0
        const val OTHER = 1
        const val TOP = 1
        const val ONCE = 1
        const val SECONDS = 12
    }
}
