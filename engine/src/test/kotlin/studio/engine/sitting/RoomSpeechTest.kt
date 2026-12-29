package studio.engine.sitting

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.SceneStarts
import studio.engine.paper.WrittenPaper
import studio.engine.vm.Input
import studio.kernel.PlaceId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class RoomSpeechTest {
    @Test
    fun onlySomebodyWithASeatIsHeardInARoom() {
        val beats =
            listOf(
                "+44 001: \"closed\"",
                "Kit: \"closed\"",
                "The sign: \"closed\"",
                "Nell: closed",
                "\"Nell: closed\"",
                "Nell:",
            )
        for (beat in beats) assertTrue(heard(beat).isEmpty(), beat)
        assertEquals(listOf(nell to "I closed"), heard("Nell: \"I closed"))
    }

    @Test
    fun everySpeechIsALineOfItsOwnAndASignIsNone() {
        assertEquals(
            listOf(nell to "I closed.", chair to "You are lying."),
            heard("Nell: \"I closed.\" Chair: \"You are lying.\""),
        )
        assertEquals(
            listOf(nell to "I closed at six."),
            heard("Nell: \"I closed at six.\" The sign on the door says \"open\"."),
        )
        assertEquals(listOf(nell to "Yes."), heard("The note reads “Closed. Chair: \"no\"”. Nell: “Yes.”"))
    }

    @Test
    fun aSpeechGoesOnInTheNextBeatAndMayStandAfterALead() {
        val said = listOf("Nell: \"I closed.\"", "\"Then I went back.\"", "A long pause. Nell: \"I took the bag.\"")
        val expected = listOf("I closed.", "Then I went back.", "I took the bag.").map { nell to it }
        assertEquals(expected, heard(*said.toTypedArray()))
        val outcome = OptionDef("One", outcome = said.map { Op.Narrate(listOf(it)) })
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Ask?", null, listOf(outcome))
        val ops =
            listOf(
                Op.Scene(hall, emptyList()),
                Op.Ask(NONE),
                Op.Narrate(listOf("\"Open\" is on the sign.")),
                Op.Lock("End", true),
            )
        val room = Room(ops, listOf(ask))
        room.play(Input.Choose(NONE, NONE))
        val sitting = sitting(from = NONE, until = LAST)
        assertEquals(expected, recordLines(room.frame(), sitting).map { it.line.by to it.line.text })
        val third =
            recordLines(room.frame(), sitting)
                .last()
                .seq
                .dec()
        val falling = SceneStarts(hall, partialBeats = persistentListOf(said[ONE]))
        val half = room.frame(third.dec())
        val frame = half.copy(director = half.director.copy(scene = falling))
        assertEquals(expected.take(TWO), recordLines(frame, sitting).map { it.line.by to it.line.text })
    }

    @Test
    fun wordsThatMayBeSomebodyElsesAreNobodys() {
        assertEquals(listOf(nell to "I closed."), heard("Nell: \"I closed.\"", "Kit: \"Never.\"", "\"Never ever.\""))
        assertEquals(
            listOf(nell to "I closed."),
            heard("Nell: \"I closed.\"", "The guard: \"Silence.\"", "\"Sit down.\""),
        )
        assertTrue(heard("\"I closed.\"").isEmpty())
        assertTrue(heard("The sign behind Nell: \"closed\"").isEmpty())
    }

    @Test
    fun aQuotationInsideASpeechKeepsItsMarks() {
        assertEquals(listOf(nell to "He said \"go\""), heard("Nell: “He said \"go\"”"))
        assertEquals(listOf(nell to "He told me “go”"), heard("Nell: \"He told me “go”\""))
    }

    @Test
    fun theNameTheScriptUsedStandsOnTheRecord() {
        val lines = lines(listOf("$ALIAS: \"You do not know me.\"", "Nell: \"But I know you.\"", "You: \"Do you?\""))
        assertEquals(listOf(ALIAS, "Nell", null), lines.map { it.called })
        assertEquals(listOf(nell, nell, ash), lines.map { it.by })
    }

    private fun lines(beats: List<String>): List<WrittenPaper.Line> =
        Room(listOf(Op.Scene(hall, beats), Op.Lock("End", true))).let { room ->
            recordLines(room.frame(), sitting(from = NONE, until = ONE)).map { it.line }
        }

    private fun heard(vararg beats: String) = lines(beats.toList()).map { it.by to it.text }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val LAST = 3
        val hall = PlaceId("hall")
    }
}
