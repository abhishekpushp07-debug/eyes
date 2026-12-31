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

    /** Both roads are past the end, so nobody is in the stretch any more when he is asked. */
    @Test
    fun aQuestionAfterTheEndOnEveryRoadIsNoneOfItsBusiness() {
        val script = SCRIPT.replace("MINUTE", "21:20").replace(SCENE, "21:16 Ravi: Achha.").replace(LAST, ASKED)
        assertEquals(emptyList(), CallFixture(folder.root.toPath()).compile(script, STRETCH + RETRY).errors)
    }

    /** Two forwarded lines are two rows of one line of the script. The writer reads what is wrong with it once. */
    @Test
    fun aForwardedMessageThatOpensAStretchIsRefusedOnce() {
        val script =
            SCRIPT
                .replace(
                    "MINUTE",
                    "21:20",
                ).replace("21:00 Ravi: Raat.", "21:00 Ravi: [forwarded: 3 messages] Raat.")
        val problem = CallFixture(folder.root.toPath()).compile(script, STRETCH).errors.single()
        assertContains(problem.message, "away from the phone")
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
        val script = SCRIPT.replace("MINUTE", "21:20").replace(SCENE, "21:05 Ravi: Achha.").replace(LAST, ASKED)
        val problem = CallFixture(folder.root.toPath()).compile(script, STRETCH + RETRY).errors.singleOrNull()
        assertContains(problem?.message.orEmpty(), "waits for the right answer. For example: e1 line 4 > Nahi")
    }

    /** In a stretch the story dials by itself. Whoever wants him to press the button ends the stretch in front of it. */
    @Test
    fun aCallThatIsHisToMakeStandsInNoTimedStretch() {
        val dials = "21:05 Ravi: Achha.\n* Calling · Ravi · ringing\n* Voice call ended · Ravi · 0 min 05 sec\n@ Ravi"
        val script = SCRIPT.replace("MINUTE", "21:20").replace(SCENE, dials)
        val hand = "[[stage]]\nat = 'event(\"Calling\")'\nhand = \"call\"\n"

        fun compile(stretch: String) =
            CallFixture(folder.root.toPath()).compile(script, stretch + hand, CallFixture.CALLS_APP).errors
        val problem = compile(STRETCH).single()
        assertContains(problem.message, "The phone waits at line 12 of the script until he calls")
        assertEquals(emptyList(), compile(STRETCH.replace("21:15", "21:04")))
        assertEquals(emptyList(), compile(STRETCH.replace(", cap = 120", "")))
    }

    private companion object {
        const val SCENE = "* 21:05 · You are at the gate · alone"
        const val LAST = "21:25 Ravi: Aao."
        const val ASKED = "? Kaun aaya?\n- [ok] Koi nahi\n- [x] Bhai"
        const val RETRY = "[[choice]]\nat = \"Kaun aaya?\"\nresolve = \"retry\"\n"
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
