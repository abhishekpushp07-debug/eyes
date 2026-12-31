package studio.script.compiler

import org.junit.Test
import kotlin.test.assertEquals

/** A thing in a film has a name for somebody who cannot see it. The name is no answer (decision 120). */
internal class FilmLabelTest {
    @Test
    fun aLabelThatIsTheRightAnswerIsRefused() {
        val label = "The bag, just after the gate"
        assertEquals(listOf("film 'yard': \"$label\" gives away \"Just after the gate\""), named(label))
    }

    @Test
    fun aLabelMayNameTheThingAndAlsoAWrongOption() {
        for (label in listOf("The bag", "The bag itself", "The bag at the gate")) {
            assertEquals(emptyList(), named(label), label)
        }
    }

    private fun named(label: String): List<String> =
        FilmTitle(FilmText.STORY, FilmText.bind())
            .change("label = \"bag\"", "label = \"$label\"")
            .faults()
            .map { it.message }
}
