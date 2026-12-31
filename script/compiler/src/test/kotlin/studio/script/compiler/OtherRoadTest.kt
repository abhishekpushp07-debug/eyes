package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Who has passed the end of a timed stretch on one road says nothing about who comes along the other. */
internal class OtherRoadTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun aSceneOnTheOtherRoadOfATimedStretchIsRefusedToo() {
        for (minute in listOf("21:04", "21:20")) {
            val script = SCRIPT.replace("MINUTE", minute)
            val problem = CallFixture(folder.root.toPath()).compile(script, STRETCH).errors.singleOrNull()
            assertEquals(ProblemCode.BIND_CALL_INVALID, problem?.code, "he comes at $minute")
            assertContains(problem?.message.orEmpty(), "away from the phone")
        }
    }

    /** Both roads are past the end, so nobody is in the stretch any more when the scene comes. */
    @Test
    fun aSceneAfterTheEndOnEveryRoadIsNoneOfItsBusiness() {
        val script =
            SCRIPT
                .replace("MINUTE", "21:20")
                .replace("* 21:05 · You are at the gate · alone", "21:16 Ravi: Achha.")
                .replace("21:25 Ravi: Aao.", "* 21:25 · You are at the gate · alone")
        assertEquals(emptyList(), CallFixture(folder.root.toPath()).compile(script, STRETCH).errors)
    }

    /** The next stretch begins only for those who say yes. The others are still in the first one. */
    @Test
    fun aStretchThatBeginsOnOneRoadEndsNothingOnTheOther() {
        val next = "[[stage]]\nat = 'message(ravi, 21:04, \"\")'\nrealtime = { until = \"21:15\" }\n"
        val script = SCRIPT.replace("MINUTE", "21:04")
        val problem = CallFixture(folder.root.toPath()).compile(script, STRETCH + next).errors.singleOrNull()
        assertContains(problem?.message.orEmpty(), "away from the phone")
    }

    /** The question stands on both roads, and only one of them reaches it in time. The refusal says which. */
    @Test
    fun whoComesInTimeOnOneRoadOnlyIsNamed() {
        val asked = "? Kaun aaya?\n- [ok] Koi nahi\n- [x] Bhai"
        val script =
            SCRIPT
                .replace("MINUTE", "21:20")
                .replace("* 21:05 · You are at the gate · alone", "21:05 Ravi: Achha.")
                .replace("21:25 Ravi: Aao.", asked)
        val retry = "[[choice]]\nat = \"Kaun aaya?\"\nresolve = \"retry\"\n"
        val problem = CallFixture(folder.root.toPath()).compile(script, STRETCH + retry).errors.singleOrNull()
        assertContains(problem?.message.orEmpty(), "waits for the right answer. For example: e1 line 4 > Nahi")
    }

    private companion object {
        const val STRETCH =
            "[[stage]]\nat = 'message(ravi, 21:00, \"\")'\nrealtime = { until = \"21:15\", cap = 120 }\n"
        val SCRIPT =
            """
            = EP 1 | Ek | 2 Jan 2030 | Raat lambi hai aur koi sota nahi.
            @ Ravi
            21:00 Ravi: Raat.
            ? Reply
            - [ok] Haan => Ravi: "Chalo." {HAAN}
            - [ok] Nahi => Ravi: "Theek." {NAHI}
            % IF HAAN | he comes
            MINUTE Ravi: Aao.
            % END
            % IF NAHI | he stays
            * 21:05 · You are at the gate · alone
            % END
            @ Ravi
            21:25 Ravi: Aao.
            ! Kal.
            """.trimIndent()
    }
}
