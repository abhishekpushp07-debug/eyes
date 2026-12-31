package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Who is in a timed stretch, when it begins, ends or is followed by another one on some roads only. */
internal class StretchRoadsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun errors(
        binding: String,
        vararg lines: String,
    ): List<Problem> {
        val script = (OPENING + lines + listOf("@ Ravi", "21:25 Ravi: Aao.", "! Kal.")).joinToString("\n")
        return CallFixture(folder.root.toPath()).compile(script, binding, TWICE).errors
    }

    @Test
    fun whoNeverCameIntoTheStretchMayGoAnywhere() {
        val began = yes("21:02 Ravi: Jaldi.")
        val stretch = stretch("21:02", "21:15")
        assertEquals(emptyList(), errors(stretch, *began, *no(GATE)))
        val problem = errors(stretch, *began, GATE).single()
        assertContains(problem.message, "away from the phone. For example: e1 line 4 > Haan")
    }

    @Test
    fun theSecondStretchIsCheckedLikeTheFirst() {
        val both = stretch("21:01", "21:03") + stretch("21:04", "21:15")
        val problem = errors(both, "21:01 Ravi: Suno.", "21:04 Ravi: Jaldi.", GATE).single()
        assertContains(problem.message, "away from the phone")
        assertEquals(SECOND_BLOCK, problem.ref?.line)
    }

    /** He is back at the phone when it begins. */
    @Test
    fun aSceneBeforeTheStretchIsOver() {
        val lines = arrayOf(GATE, "@ Ravi", "21:06 Ravi: Aa gaye?", "21:07 Ravi: Bolo.")
        assertEquals(emptyList(), errors(stretch("21:06", "21:15"), *lines))
    }

    /** The minute of the end is no longer in it. */
    @Test
    fun atTheMinuteOfTheEndTheStretchIsOver() {
        val retry = "[[choice]]\nat = \"Kaun aaya?\"\nresolve = \"retry\"\n"
        val asked = arrayOf("? Kaun aaya?", "- [ok] Koi nahi", "- [x] Bhai")
        val stretch = stretch("21:01", "21:15") + retry
        assertEquals(emptyList(), errors(stretch, "21:01 Ravi: Suno.", "21:15 Ravi: Ab bolo.", *asked))
        assertContains(
            errors(stretch, "21:01 Ravi: Suno.", "21:14 Ravi: Ab bolo.", *asked).single().message,
            "right answer",
        )
    }

    /** Who said yes is past the end at his scene. The other one is not at hers. */
    @Test
    fun theSceneThatIsReachedInTimeIsNamed() {
        val late = yes("21:16 Ravi: Der ho gayi.", "* 21:17 · You are at the shop · alone")
        val problem = errors(stretch("21:01", "21:15"), "21:01 Ravi: Suno.", *late, *no(GATE)).single()
        assertContains(problem.message, "The scene at line 14 of the script")
    }

    private fun stretch(
        from: String,
        until: String,
    ) = "[[stage]]\nat = 'message(ravi, $from, \"\")'\nrealtime = { until = \"$until\", cap = 120 }\n"

    private fun yes(vararg lines: String) = arrayOf("% IF HAAN | he said yes", *lines, "% END", "@ Ravi")

    private fun no(vararg lines: String) = arrayOf("% IF -HAAN | he said no", *lines, "% END")

    private companion object {
        const val TWICE = "\n[pacing]\ntimedStretches = 2\n"

        /** Line of the binding file. */
        const val SECOND_BLOCK = 4
        const val GATE = "* 21:05 · You are at the gate · alone"
        val OPENING =
            listOf("= EP 1 | Ek | 2 Jan 2030 | Raat lambi hai aur koi sota nahi.", "@ Ravi", "21:00 Ravi: Raat.") +
                listOf("? Reply", "- [ok] Haan => Ravi: \"Chalo.\" {HAAN}", "- [ok] Nahi => Ravi: \"Theek.\"")
    }
}
