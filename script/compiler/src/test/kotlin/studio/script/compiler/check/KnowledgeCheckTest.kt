package studio.script.compiler.check

import studio.kernel.ProblemCode
import studio.script.compiler.SmallTitle
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Lines of made-up seasons.
internal class KnowledgeCheckTest {
    private val title =
        SmallTitle(
            """
            @ Tove
            09:00 Tove: Where do we meet?
            ? Who gets the hour?
            - [ok] Tove => Good. {HER}
            - [ok] Rask => Good. {HIM}
            % IF HER | She has it
            @ Tove
            09:10 ME: Nine sharp, by the pump.
            % END
            % IF HIM | He has it
            @ Rask
            09:10 ME: Nine sharp, by the pump.
            % END
            """,
            """
            @ Rask
            08:50 Rask: The pump squeaks, by the way.
            % IF HIM | He says it
            09:01 Rask: You are late for the pump.
            % END
            @ Tove
            09:20 Tove: Rask knows about the pump.
            @ Rask
            09:30 ME: So you were at the pump.
            09:31 Rask: I was, all morning.
            """,
        )

    private fun faults(
        acts: String,
        watch: String = "",
        told: String = """["e1 message(tove, 9:10, \"Nine sharp\")", "e1 message(rask, 9:10, \"Nine sharp\")"]""",
    ): List<Pair<Int?, String>> {
        val fact = "[[fact]]\nid = \"meet\"\nis = \"When they meet\""
        val text = "$fact\ntold = $told\nacts = ['e2 message(rask, \"$acts\")']"
        val checked = title.with("ledger" to text, "watch" to watch)
        val found = checked.problems.filter { it.code == ProblemCode.STORY_FACT_BEFORE_KNOWN }
        return found.filter { it.ref?.file == "seasons/s1/e2.story" }.map { it.ref?.line to it.message }
    }

    private val later = """["e1 message(rask, 9:10, \"Nine sharp\")", "e2 message(rask, \"So you were\")"]"""

    @Test
    fun whoActsWasToldInEveryWorldInWhichHeActs() {
        val (squeak) = faults("The pump squeaks")
        assertEquals(3, squeak.first)
        assertContains(squeak.second, "in the world -HIM")
        assertContains(squeak.second, "Nothing later")
        assertEquals(emptyList(), faults("You are late"), "it stands in the branch in which he was told")
        assertEquals(emptyList(), faults("I was, all", told = later), "he hears it one line before")
    }

    @Test
    fun aLineThatComesTooLateIsNamed() {
        val (squeak) = faults("The pump squeaks", told = later)
        assertContains(squeak.second, "He learns it at seasons/s1/e2.story:10")
        val never = """['e1 message(tove, "Where do")']"""
        val (nobody) = faults("The pump squeaks", told = never)
        assertContains(nobody.second, "told him yet. Nothing later")
    }

    @Test
    fun aWindowIsAWayToKnowIt() {
        val window = "[[watch]]\nid = 'desk'\nreader = 'rask'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']\n"
        assertEquals(emptyList(), faults("The pump squeaks", watch = window))
        val late = window + "from = 'e2 message(tove, \"Rask knows\")'"
        assertEquals(1, faults("The pump squeaks", watch = late).size, "he cannot read what was before the window")
        assertEquals(1, faults("The pump squeaks", watch = "$late\npast = true").size, "he scrolls up too late")
        assertEquals(emptyList(), faults("I was, all", watch = "$late\npast = true"))
    }
}
