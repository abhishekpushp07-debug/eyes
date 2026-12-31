package studio.surfaces

import studio.engine.paper.WrittenPapers
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.surfaces.hearing.plan
import studio.surfaces.hearing.sheet
import studio.ui.phone.plugin.maskedNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** One hearing on the road from the engine to the page. */
@Suppress("MagicNumber") // Numbers of lines, counted by hand.
internal class SittingSheetTest {
    private val talk =
        listOf(
            spoken("All rise.", "10:02"),
            spoken("Kit: \"We are sitting.\"", "10:02"),
            spoken("Theo: \"When did you close?\"", "10:04"),
            spoken(
                "Voice: \"At six, as on every evening of the last eleven years. I locked the gate myself.\"",
                "10:04",
            ),
            spoken("Ada: \"I have a question.\"", "10:05"),
        )

    @Test
    fun aLineKeepsItsNumberItsSpeakerAndItsTime() =
        HearingSession(talk).use { hearing ->
            val sheet = hearing.view.sheet(hearing.cast)
            assertEquals("The van in the yard", sheet.title)
            assertEquals(listOf(1, 2, 3, 4), sheet.rows.map { it.number })
            assertEquals(listOf("Kit", "Theo", "Voice", "Ada"), sheet.rows.map { it.who })
            assertEquals(listOf("10:02", "10:04", "", "10:05"), sheet.rows.map { it.time })
            assertEquals(listOf("Ada"), sheet.rows.filter { it.ours }.map { it.who })
        }

    @Test
    fun aLineIsTypedAtThePaceOfItsWordsAndNeverLongerThanABreath() =
        HearingSession(talk).use { hearing ->
            val rows = hearing.view.sheet(hearing.cast).rows
            assertEquals(45L * "We are sitting.".length, rows.first().spokenMs)
            assertEquals(1_800L, rows.maxOf { it.spokenMs })
        }

    @Test
    fun aHindiWordTakesAsLongAsItHasWrittenLetters() =
        HearingSession(listOf(spoken("Nell: \"पिता\"", "10:03"))).use { hearing ->
            val father =
                hearing.view
                    .sheet(hearing.cast)
                    .rows
                    .single()
            assertEquals("पिता", father.words)
            assertEquals(45L * 2, father.spokenMs)
        }

    @Test
    fun aPaperHeLaidDownIsStampedAndNobodySpeaksItsLine() {
        val talk = listOf(spoken("Nell: \"$AT_HOME\"", "10:03"))
        HearingSession(talk, listOf(paperQuestion(vanLine), paperQuestion(vanLine))).use { hearing ->
            hearing.play(Target.Against(atHome, vanLine))
            val sheet = hearing.view.sheet(hearing.cast)
            val paper = sheet.rows.single { it.stamp.isNotEmpty() }
            assertEquals(listOf("D-1", "Ada"), listOf(paper.stamp, paper.who))
            assertTrue(GATE_BOOK in paper.words && paper.ours)
            assertEquals(0L, paper.spokenMs)
            assertEquals(AT_HOME, sheet.answered(held = null)?.words)
        }
    }

    /** The story does not say yet whose voice it is. The page and the room do not say it either, and his paper still finds the line. */
    @Test
    fun aHiddenWitnessLightsNobodyAndIsStillTheOneHeAnswers() =
        HearingSession(talk.dropLast(1)).use { hearing ->
            val sheet = hearing.view.sheet(hearing.cast)
            assertEquals("Voice", sheet.answered(held = null)?.who)
            val seats = hearing.view.plan().seats
            assertEquals(emptyList(), seats.filter { it.speaks })
            assertEquals(listOf("Kit", "Theo", null, "Voice", "Ada"), seats.map { it.name })
        }

    /** Only the chair has said a word. Everybody else is a figure, on the seat, in the record and in what the bench says. */
    @Test
    fun nobodyIsNamedBeforeHeKnowsTheName() {
        val laid = Sitting.Answer("$atHome", theo, Target.File(ticket))
        val floor = listOf(Sitting.Floor(from = hearingLine(0), who = theo))
        val quiet = { sitting: Sitting ->
            sitting.copy(moves = sitting.moves.map { it.copy(answers = listOf(laid)) }, floors = floor)
        }
        val talk = listOf(spoken("Kit: \"We are sitting.\"", "10:02"))
        HearingSession(talk, listOf(paperQuestion(vanLine), paperQuestion(vanLine)), sitting = quiet).use { hearing ->
            val seats = hearing.view.plan().seats
            assertEquals(listOf("Kit", null, null, maskedNumber("+44 001"), "Ada"), seats.map { it.name })
            hearing.play(Target.Against(atHome, vanLine))
            val paper =
                hearing.view
                    .sheet(hearing.cast)
                    .rows
                    .single { it.stamp == "T-1" }
            assertEquals("", paper.who)
            val kept = WrittenPapers(hearing.session).now(hearing.state).single()
            assertEquals(hearing.view.sheet(hearing.cast).rows, kept.sheet(hearing.cast).rows, "the same in his files")
        }
    }

    @Test
    fun theRoomKnowsWhoSpeaksAndWhoseTurnItIs() {
        val floor = listOf(Sitting.Floor(from = hearingLine(3), who = theo))
        HearingSession(talk, sitting = { it.copy(floors = floor) }).use { hearing ->
            val seats = hearing.view.plan().seats
            assertEquals(listOf("Theo"), seats.filter { it.floor }.map { it.name })
            assertEquals(listOf("Ada"), seats.filter { it.speaks }.map { it.name })
        }
        HearingSession(talk, sitting = { it.copy(kind = Sitting.Kind.INTERROGATION) }).use { hearing ->
            assertTrue(hearing.view.plan().across)
        }
    }
}
