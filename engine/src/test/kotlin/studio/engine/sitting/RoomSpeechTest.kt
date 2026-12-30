package studio.engine.sitting

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.SceneStarts
import studio.engine.paper.WrittenPaper
import studio.engine.vm.Input
import studio.kernel.PlaceId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.RoomSpeeches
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

    /** Every way of writing is tried with straight marks, with curled ones, and in another script. */
    @Test
    fun twoSpeakersInOneBeatAreTwoLines() {
        val both = listOf(nell to "I closed.", chair to "You are lying.")
        assertEquals(both, heard("Nell: \"I closed.\" Chair: \"You are lying.\""))
        assertEquals(both, heard("Nell: “I closed.” She stops. Chair: “You are lying.”"))
        assertEquals(
            listOf(nell to "मैंने बंद किया।", chair to "झूठ।"),
            heard("Nell: “मैंने बंद किया।” वह रुकती है। Chair: “झूठ।”"),
        )
        assertEquals(both, heard("Nell: \"I closed.\" Turning to Nell, Chair: \"You are lying.\""))
    }

    @Test
    fun whatOnePersonSaysInOneBeatIsOneLine() {
        val always = listOf(nell to "I closed at six. I always do.")
        assertEquals(always, heard("Nell: \"I closed at six.\" She looks at the door. \"I always do.\""))
        assertEquals(always, heard("Nell: “I closed at six.” (She looks at the door.) “I always do.”"))
        assertEquals(listOf(nell to "I closed, at six."), heard("Nell: \"I closed,\" she says, \"at six.\""))
        assertEquals(listOf(nell to "I closed at six."), heard("Nell: “I closed” — she stops — “at six.”"))
        assertEquals(
            listOf(nell to "मैंने छह बजे बंद किया। हमेशा।"),
            heard("Nell: “मैंने छह बजे बंद किया।” वह दरवाज़े को देखती है। “हमेशा।”"),
        )
        assertEquals(
            listOf(nell to "I closed.", chair to "At six? Really?"),
            heard("Nell: \"I closed.\" Chair: \"At six?\" \"Really?\""),
        )
    }

    @Test
    fun aSignIsNotOnTheRecord() {
        val closed = listOf(nell to "I closed at six.")
        for (sign in listOf(
            "The sign on the door says \"open\".",
            "The sign on the door says “open”.",
            "The sign reads: \"open\"",
        )) {
            assertEquals(closed, heard("Nell: \"I closed at six.\" $sign"), sign)
        }
        assertEquals(listOf(nell to "मैंने बंद किया।"), heard("Nell: “मैंने बंद किया।” दरवाज़े पर लिखा है “खुला”"))
        val around = "Nell: \"I closed at six.\" The sign says \"open\". \"I always do.\""
        assertEquals(listOf(nell to "I closed at six. I always do."), heard(around))
        assertEquals(closed, heard("Nell: \"I closed at six.\" The sign reads: \"open\". \"Till nine.\""))
        assertEquals(listOf(nell to "Yes."), heard("The note reads “Closed. Chair: \"no\"”. Nell: “Yes.”"))
    }

    /** Whoever is spoken to does not speak, and a longer name that nobody knows is somebody else. */
    @Test
    fun aNameInTheMiddleOfASentenceIsNotTheSpeaker() {
        for (beat in listOf(
            "Nell turns to Chair: \"You are lying.\"",
            "Old Nell: \"I closed.\"",
            "The sign behind Nell: \"closed\"",
        )) {
            assertTrue(heard(beat).isEmpty(), beat)
        }
    }

    @Test
    fun aSpeechGoesOnInTheNextBeatAndMayStandAfterALead() {
        val said = listOf("Nell: \"I closed.\"", "\"Then I went back.\"", "A long pause. Nell: \"I took the bag.\"")
        val expected = listOf("I closed.", "Then I went back.", "I took the bag.").map { nell to it }
        assertEquals(expected, heard(*said.toTypedArray()))
        assertEquals(expected.take(TWO), heard(said.first(), "She looks up. ${said[ONE]}"))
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
    }

    @Test
    fun aNameThatTwoPeopleShareIsTheOneTheScriptMeans() {
        val cast =
            Cast(
                listOf(Contact(nell, "Nell", aliases = listOf("Guard", "Guard at the door")), Contact(kit, "Guard")),
                emptyList(),
            )
        val said = RoomSpeeches(cast).hear("Guard: \"Stop.\" He waits. Guard at the door: \"Go on.\"")
        assertEquals(listOf("Guard" to "Stop.", "Guard at the door" to "Go on."), said.map { it.called to it.words })
        assertEquals(cast.resolve("Guard")?.id, said.first().who)
    }

    @Test
    fun aNewLineOfTheScriptOrAMessageEndsASpeech() {
        val closed = Op.Narrate(listOf("Nell: \"I closed.\""))
        val open = Op.Narrate(listOf("\"Open\" is on the sign."))
        val outcome = OptionDef("One", outcome = listOf(closed, says(chair, "Stop."), open))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Ask?", null, listOf(outcome))
        val ops = listOf(Op.Scene(hall, emptyList()), closed, open, Op.Ask(NONE), Op.Lock("End", true))
        val room = Room(ops, listOf(ask))
        room.play(Input.Choose(NONE, NONE))
        val said = recordLines(room.frame(), sitting(from = NONE, until = ops.lastIndex)).map { it.line.text }
        assertEquals(listOf("I closed.", "I closed.", "Stop."), said)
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
