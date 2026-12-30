package studio.script.model.story

import org.junit.Test
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import kotlin.test.assertEquals

internal class RoomSpeechTest {
    private val cast =
        Cast(
            listOf(
                Contact(ContactId("ash"), "Ash", kind = ContactKind.ME),
                Contact(ContactId("nell"), "Nell", aliases = listOf("Miss N")),
                Contact(ContactId("chair"), "Chair"),
            ),
            emptyList(),
        )

    @Test
    fun aNameRightBeforeAQuotationSaysIt() {
        for ((beat, said) in listOf(
            "Nell: \"I closed.\"" to "nell I closed.",
            "A pause. Miss N: “I closed.”" to "nell I closed.",
            "You: \"Did you?\"" to "ash Did you?",
            "Nell: \"I closed,\" she says, \"at six.\"" to "nell I closed, at six.",
            "Nell: \"I closed.\" She waits. \"At six.\"" to "nell I closed. At six.",
        )) {
            assertEquals(listOf(said) to emptyList<String>(), hear(beat), beat)
        }
    }

    @Test
    fun aQuotationThatCouldBeSpeechAndIsNobodysIsLost() {
        for ((beat, lost) in listOf(
            "A stranger: \"Stop.\"" to listOf("\"Stop.\""),
            "Nell turns to Chair: “You are lying.”" to listOf("“You are lying.”"),
            "\"I closed.\" She waits. \"At six.\"" to listOf("\"I closed.\"", "\"At six.\""),
            "The sign says \"open\"." to emptyList(),
        )) {
            assertEquals(emptyList<String>() to lost, hear(beat), beat)
        }
    }

    @Test
    fun afterAStrangerNobodyGoesOnUntilANameComes() {
        val beats =
            arrayOf(
                "Nell: \"I closed.\"",
                "\"At six.\"",
                "A stranger: \"Never.\"",
                "\"Never ever.\"",
                "Chair: \"Quiet.\"",
            )
        val said = listOf("nell I closed.", "nell At six.", "chair Quiet.")
        assertEquals(said to listOf("\"Never.\"", "\"Never ever.\""), hear(*beats))
    }

    @Test
    fun aNewStartForgetsTheSpeaker() {
        val speeches = RoomSpeeches(cast)
        val lost = mutableListOf<String>()
        speeches.hear("Nell: \"I closed.\"", lost::add)
        speeches.startAnew()
        assertEquals(emptyList(), speeches.hear("\"At six.\"", lost::add))
        assertEquals(listOf("\"At six.\""), lost)
    }

    /** What is said, and what is lost. */
    private fun hear(vararg beats: String): Pair<List<String>, List<String>> {
        val speeches = RoomSpeeches(cast)
        val lost = mutableListOf<String>()
        val said = beats.flatMap { speeches.hear(it, lost::add) }
        return said.map { "${it.who.value} ${it.words}" } to lost
    }
}
