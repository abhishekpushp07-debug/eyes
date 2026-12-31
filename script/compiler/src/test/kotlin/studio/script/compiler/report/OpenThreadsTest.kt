package studio.script.compiler.report

import org.junit.Test
import studio.script.compiler.bind.THREADS
import studio.script.compiler.bind.WrittenTitle
import kotlin.test.assertContains
import kotlin.test.assertNotNull

internal class OpenThreadsTest {
    private val copy = "'e3 message(floor, 08:31, \"I found the copy\")'"
    private val back = "'e4 message(floor, 08:52, \"The folder is back, and so is Sedge\")'"
    private val owes = "'e3 message(floor, 08:32, \"He still owes\")'"

    private fun WrittenTitle.line(id: String): String =
        assertNotNull(OpenThreads.page(source, listOf(season()))).lines().single { "**$id**" in it }

    /** Two flags keep the promise, so there are three kinds of road on which it stays open. The writer needs all of them. */
    @Test
    fun aPromiseIsNamedOpenOnEveryRoadThatLeavesIt() {
        val line = WrittenTitle().change(THREADS, copy to back).line("copy")
        assertContains(line, "kept e4 line 29 · open on the road -SHOP and on -QUIET and on -QUIET-SHOP. For example:")
    }

    /** Whoever named Wick is not asked again on Wednesday. The writer gets the road with one turn and not the one with two. */
    @Test
    fun theExampleIsTheShortestRoad() {
        val found = "08:31 Wick: I found the copy, as I said. It was under my desk."
        val told = "- [ok] Say: \"Thank you.\" => Wick: \"Good.\" {TOLD}"
        val asked = "? Reply\n$told\n- [ok] Say: \"When?\" => Wick: \"Today.\""
        val title =
            WrittenTitle()
                .change("seasons/s1/e3.story", found to "$found\n$asked")
                .change("seasons/s1/e4.story", "% IF QUIET+SHOP |" to "% IF TOLD |")
                .change(THREADS, copy to back)
        assertContains("${title.line("copy")}\n", "open on the road -TOLD. $NAMED\n")
    }

    /** Either line keeps it, one on each road. So nothing is open, and no road has it twice. */
    @Test
    fun twoLinesOnTwoRoadsKeepItTogether() {
        val line = WrittenTitle().change(THREADS, copy to "$copy, $owes").line("copy")
        assertContains("$line\n", "kept e3 line 11 or e3 line 8 · open nowhere\n")
    }

    /** A road on which nothing keeps it is told with all that is missing there, for each of the lines. */
    @Test
    fun anOpenRoadNamesWhatIsMissingForEachLine() {
        val line = WrittenTitle().change(THREADS, copy to "$copy, $back").line("copy")
        assertContains(line, "open on the road WICK or -SHOP and on WICK or -QUIET and on WICK or -QUIET-SHOP.")
    }

    /** Three lines keep it, and no road comes by all of them. The writer reads which two stand on the one that is named. */
    @Test
    fun keptTwiceNamesTheLinesOfThatRoad() {
        val list = "'e2 message(tarn, 08:31, \"Here is the list\")'"
        val line = WrittenTitle().change(THREADS, list to "$list, $owes, $copy").line("list")
        assertContains("$line\n", "kept twice, e2 line 5 and e3 line 8. $NAMED\n")
    }

    /** It takes two answers to make it, and the one that keeps it asks for one of them only. */
    @Test
    fun aPromiseOfTwoAnswersIsMadeWithBoth() {
        val line = WrittenTitle().change(THREADS, "flag QUIET" to "flag QUIET+WICK").line("silence")
        assertContains(
            line,
            "made with QUIET+WICK · kept e4 line 26 · open nowhere · kept e4 line 26 before it was made.",
        )
    }

    private companion object {
        const val NAMED = "For example: e1 line 26 > Wick, with the second key"
    }
}
