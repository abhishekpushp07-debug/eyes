package studio.script.compiler

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.ProblemCode
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.InteractionBinding
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** `asked = true` says that somebody asks for a page in so many words. It stands at a question that a page answers. */
internal class AskedProofTest {
    @Test
    fun theWordOfTheWriterReachesTheQuestionAndWithoutItNothingChanges() {
        val asked = SmallTitle(EVENING).bind(FIRST, "$COUNTER\nasked = true").fields()
        assertEquals(JsonPrimitive(true), asked["asked"])
        val quiet = SmallTitle(EVENING).bind(FIRST, "$COUNTER\nweight = \"heavy\"").fields()
        assertNull(quiet["asked"])
    }

    @Test
    fun aQuestionThatNoPageAnswersCannotBeAskedSo() {
        val season = SmallTitle(EVENING).season
        val anchors = Anchors(season, season.episodes.single())
        for (place in listOf("$COUNTER\npresent = \"tool\"\ntool = \"search\"", TEA)) {
            fun read(asked: Boolean) =
                InteractionBinding.read(anchors, block("choice", place.removePrefix(HEAD) + "\nasked = $asked"))
            val problem = read(asked = true).problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_INVALID, problem.code, place)
            assertContains(problem.message, "[pin")
            assertNotNull(read(asked = false).getOrNull(), place)
        }
    }

    @Test
    fun itIsYesOrNo() {
        for (bad in listOf("\"Tove\"", "1", "\"true\"")) {
            val read = BindingFile.parse("e1.bind.toml", "$COUNTER\nasked = $bad\n")
            assertEquals(ProblemCode.BIND_INVALID, read.problemsOrEmpty().single().code, bad)
        }
    }

    private fun SmallTitle.fields() =
        episodes.single().pack.run {
            val question = interactions.indexOfFirst { it.present == Presentation.PROOF }
            val pc = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
            assertNotNull(direction["choice.$pc"], "$direction")
        }

    private companion object {
        const val FIRST = 1
        const val HEAD = "[[choice]]\n"
        const val COUNTER = "${HEAD}at = \"What do you put\""
        const val TEA = "${HEAD}at = \"Tea?\""
        val EVENING =
            """
            @ Tove
            10:00 Tove: Look at this.
            + P01 | The slip | It has a number.
            10:01 Tove: Show me one page.
            ? What do you put on the table?
            - [pin P01] The slip => Tove: "That is it."
            10:02 Tove: Do you want tea?
            ? Tea?
            - [ok] Yes => Tove: "Good."
            - [ok] No => Tove: "Later then."
            """
    }
}
