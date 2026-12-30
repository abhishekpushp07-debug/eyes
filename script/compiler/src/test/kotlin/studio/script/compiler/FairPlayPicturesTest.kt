package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A question about a picture needs it on the phone of its own evening, sent to him or in the gallery. */
@Suppress("MagicNumber") // Lines of the sample.
internal class FairPlayPicturesTest {
    @Test
    fun aPictureThatALineAddsToTheGalleryIsNotThereBeforeIt() {
        val row = photo("at = 'message(tove, \"The gate\")'\n")
        assertEquals(emptyList(), find("$DOWN\n$ASK" to row + QUESTION))
        assertEquals(emptyList(), find("$ASK\n$DOWN" to photo() + QUESTION), "there before the evening")
        val late = find("$ASK\n$DOWN" to row + QUESTION).single()
        assertTrue(late.startsWith("3 On every road") && "the picture gate comes later or not at all" in late, late)
    }

    /** Neither the row nor the message of yesterday puts it into tonight's gallery, and the writer hears what does. */
    @Test
    fun aPictureOfTheEveningBeforeHasToBeRepeated() {
        val sent = "$DOWN [photo]" to "[[art]]\nat = 'message(tove, \"The gate\")'\nassets = [\"gate\"]\n"
        for (first in listOf(DOWN to photo(), sent)) {
            val told = find(first, ASK to QUESTION).single()
            assertTrue(
                "the picture gate comes only in another episode, write its [[photo]] in this one too" in told,
                told,
            )
            assertEquals(emptyList(), find(first, ASK to photo() + QUESTION))
        }
    }

    /** His phone counts midnights, and one of them can pass between the picture and its question. */
    @Test
    fun aPictureWhoseDaysEndBeforeItsQuestionIsTold() {
        fun asked(minute: String) = "23:50 Tove: Look at the gate.\n$minute Tove: And now?\n$ASK"
        val row = photo("deleted = \"30 Jan 2031, 05.02\"\n", made = "29 Jan 2031, 05.02") + QUESTION
        assertEquals(emptyList(), find(asked("23:55") to row), "its last day")
        val gone = find(asked("00:10") to row).single()
        assertTrue("the picture gate comes no more, its days among the deleted ones are over by then" in gone, gone)
    }

    /** Each finding with the line of the question, in the episode that asks. */
    private fun find(vararg evenings: Pair<String, String>): List<String> {
        val title = SmallTitle(*evenings.map { "@ Tove\n${it.first}" }.toTypedArray())
        evenings.forEachIndexed { index, (_, rows) -> title.bind(index.inc(), rows) }
        val found = title.with().problems
        assertEquals(emptyList(), found.filter { it.severity == Severity.ERROR })
        return found.filter { it.code == ProblemCode.STORY_ANSWER_ABSENT }.map { "${it.ref?.line} ${it.message}" }
    }

    private fun photo(
        more: String = "",
        made: String = "1 Mar 2031, 05.02",
    ) = "[[photo]]\nasset = \"gate\"\n${more}made = \"$made\"\n"

    private companion object {
        const val DOWN = "06:09 Tove: The gate is in your gallery."
        const val ASK = "? What came?\n- [ok] The van => Yes.\n- [x] A bus => No."
        const val QUESTION =
            "[[choice]]\nat = \"What came\"\npresent = \"tool\"\ntool = \"search\"\n" +
                "[[choice.option]]\nat = \"The van\"\ntargets = ['detail(gate, made)']\n" +
                "[[choice.option]]\nat = \"A bus\"\ntargets = ['text(\"bus\")']\n"
    }
}
