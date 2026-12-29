package studio.engine.sitting

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.engine.vm.Input
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class RecordMarksTest {
    private val claim = ClaimId("closed")
    private val second = Target.Line(register, TOP.inc())
    private val exhibit =
        Round(
            move(MoveKind.EXHIBIT).copy(
                strikes = listOf(FIRST),
                answers = listOf(Sitting.Answer(FIRST, nell, Target.File(slip))),
            ),
            listOf(
                OptionDef(
                    "One",
                    targets = listOf(Target.Against(claim, second)),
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
        Round(move(MoveKind.CHAIN), listOf(OptionDef("Both", targets = listOf(Target.Against(claim, SetOf(proofs))))))

    private fun move(kind: MoveKind) = Sitting.Move(FIRST, kind)

    private fun Room.marks(revealed: Int = world.seq) =
        assertNotNull(view(revealed))
            .record.lines
            .filter { it.mark != null }
            .map { "${it.mark}|${it.text}" }

    @Test
    fun everyAnswerIsOneMarkInOrder() {
        val room = hearing(exhibit, question, objection, plea, chain)
        room.play(Input.Submit(FIRST, Target.Against(claim, second)))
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
        val view = assertNotNull(SittingBook(room.pack).open(room.frame(), null, room::answers)).view
        assertEquals(
            "A paper · put to “Nobody came.”",
            view.record.lines
                .single { it.mark == "D-1" }
                .text,
        )
    }

    /** One question of the hearing, with the writer's notes for it. */
    private data class Round(
        val move: Sitting.Move,
        val options: List<OptionDef>,
        val note: JsonObject = JsonObject(emptyMap()),
        val resolution: Resolution = Resolution.COMMIT,
    ) {
        private val tool =
            move.kind.name.lowercase().takeIf {
                move.kind == MoveKind.EXHIBIT ||
                    move.kind == MoveKind.CHAIN
            }
        private val present = if (tool == null) Presentation.CARD else Presentation.TOOL

        fun ask() = InteractionDef(present, tool, resolution, "Which?", null, options)
    }

    private fun hearing(
        vararg rounds: Round,
        before: List<Op> = emptyList(),
    ): Room {
        val opening =
            listOf(
                enter(desk),
                Op.Sys(SysEvent("event", mapOf("text" to "All rise")), at("10:00")),
                says(nell, "I closed at six.", "10:01"),
                says(nell, "Nobody came.", "10:02"),
            ) + before
        val ops = opening + rounds.indices.flatMap { listOf(Op.Ask(it), says(chair, "Go on.")) } + Op.Lock("End", true)
        val moves =
            rounds.mapIndexed {
                ask,
                round,
                ->
                round.move.copy(ask = ask)
            }
        val notes =
            rounds.withIndex().associate { (ask, round) ->
                "choice.${ops.indexOf(Op.Ask(ask))}" to
                    JsonObject(claims + round.note)
            }
        return Room(
            ops,
            rounds.map { it.ask() },
            notes,
            sittings = mapOf("first" to sitting(ONCE, ops.lastIndex, moves)),
        )
    }

    private val claims =
        buildJsonObject {
            putJsonArray("claim") {
                addJsonObject {
                    put("id", claim.value)
                    put("from", "message(nell, 10:01, \"closed at six\")")
                }
            }
        }

    private fun deadline(pass: Int? = null) =
        buildJsonObject {
            put("deadline", SECONDS)
            pass?.let { put("onTimeout", it) }
        }

    private companion object {
        const val FIRST = 0
        const val OTHER = 1
        const val TOP = 1
        const val ONCE = 1
        const val SECONDS = 12
    }
}
