package studio.script.compiler.check

import studio.kernel.ProblemCode
import studio.script.compiler.faultsAfter
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The question of `p61` about her own words, made unfair in every way there is. As it is, it is fair in four worlds. */
@Suppress("MagicNumber") // Lines of the fixture's story.
internal class FairLeakTest {
    private val ledger = "book/ledger.toml"
    private val story = "seasons/s1/e1.story"
    private val riser = "21:47 Odell: I'm an early riser myself. Before the lorries wake up."

    /** The number and the messages of the faults that [edits] make. */
    private fun unfair(
        file: String,
        vararg edits: Pair<String, String>,
    ): Pair<Int, String> {
        val all = faultsAfter("p61", file, *edits)
        val found = all.filter { it.code == ProblemCode.STORY_WATCH_UNFAIR }
        assertTrue(found.isNotEmpty(), all.toString())
        return found.size to
            found
                .map { it.message }
                .distinct()
                .joinToString()
    }

    @Test
    fun oneWordingLeavesNothingToCompare() {
        val one = "  'e1 message(ivo, 18:24, \"Tomorrow at the weighbridge\")',\n"
        val (count, message) = unfair(ledger, one to "")
        assertEquals(2, count, "in both worlds in which he got that one")
        assertContains(message, "in one way only")
    }

    @Test
    fun whatComesBackBelongsToOneVersion() {
        val both =
            unfair(
                story,
                riser to "21:47 Odell: I'm an early riser. Before the lorries wake up. When the last lorry has gone.",
            )
        assertEquals(1, both.first)
        assertContains(both.second, "words of 2 versions")
        val none = unfair(story, riser to "21:47 Odell: I'm an early riser myself. The weighbridge is lovely.")
        assertEquals(1, none.first)
        assertContains(none.second, "no words that only one message has")
    }

    @Test
    fun whoeverUsesTheWordsCouldHaveReadThem() {
        val (count, message) = unfair("book/watch.toml", "given = \"BEA_PAID\"" to "given = \"NAMED\"")
        assertEquals(2, count)
        assertContains(message, "odell has no way to have read")
    }

    @Test
    fun theRightOptionIsTheOneWhoGotThem() {
        val binding = "seasons/s1/e1.bind.toml"
        val swapped = unfair(binding, "contact(bea)" to "contact(joss)")
        assertEquals(2, swapped.first)
        assertContains(swapped.second, "The right option")
        val message = "message(bea, 18:20, \\\"Half past six\\\")"
        val his = "message(ivo, 18:24, \\\"Tomorrow at the weighbridge\\\")"
        val (count, wrong) = unfair(binding, "contact(bea)" to message, "contact(ivo)" to his)
        assertEquals(1, count, "her message is right only in the world in which it holds these words: $wrong")
        assertContains(unfair(binding, "contact(bea)" to message).second, "Every option has to name a person")
    }

    @Test
    fun theWordsHaveToBeThereWhenItIsAsked() {
        val first = "came = [\n  \"e1 message(odell, 21:47, \\\"I'm an early riser\\\")\","
        val late = unfair(ledger, first to "came = [\n  'e2 message(harm, \"I was afraid\")',")
        assertContains(late.second, "in the episode of the question")
        val question = "at = \"e1 Those are your words\""
        val message = "at = 'e1 message(joss, \"The boat wants\")'"
        assertContains(unfair(ledger, question to message).second, "is no question")
    }
}
