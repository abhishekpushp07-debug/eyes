package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class SittingCheckTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** One change to the good episode, wherever its words stand. */
    private fun changed(vararg changes: Pair<String, String>): Room {
        for ((old, _) in changes) assertContains(STORY + BINDING, old)

        fun String.with() = changes.fold(this) { text, (old, new) -> text.replace(old, new) }
        return Room.of(temp.newFolder().toPath(), STORY.with(), BINDING.with())
    }

    private fun problems(vararg changes: Pair<String, String>): List<Problem> = changed(*changes).problems

    /** The one problem, at the line that holds [line]. */
    private fun refused(
        sentence: String,
        vararg changes: Pair<String, String>,
        line: String = changes.first().second,
        code: ProblemCode = ProblemCode.BIND_SITTING_INVALID,
    ) {
        val problem = problems(*changes).single()
        assertContains(problem.message, sentence)
        assertEquals(code to Severity.ERROR, problem.code to problem.severity)
        val text = changes.fold(BINDING) { text, (old, new) -> text.replace(old, new) }
        assertContains(text.lines()[assertNotNull(problem.ref).line.dec()], line)
    }

    @Test
    fun aGoodSittingPassesWithoutAWord() {
        assertEquals(emptyList(), problems())
        val title = Fixtures.repoRoot().resolve("titles/_fixtures/p70")
        assertEquals(emptyList(), Room(title).problems)
    }

    @Test
    fun aMoveStandsInItsSitting() {
        refused(
            "asked outside the sitting",
            UNTIL to UNTIL.replace("The bench rises", "Kit: \"Sign, please"),
            line = "Which paper",
        )
        refused("asked outside the sitting", UNTIL to "until = \"Which paper do you sign?\"", line = "{ at = \"Which")
    }

    @Test
    fun twoSittingsShareNoLine() {
        val second =
            """

            [sittings.second]
            kind = "hearing"
            name = "Second"
            from = 'event("The bench rises")'
            until = 'event("The door")'
            seats = []
            moves = []
            degrees = [{ id = "over", words = "Over." }]
            """.trimIndent()
        assertEquals(emptyList(), problems(PLEA to "$PLEA\n$second"))
        val chair = "seats = [{ who = \"kit\", role = \"Chair\", side = \"bench\" }]"
        val early = second.replace("The bench rises", "Kit: \"Sign, please").replace("seats = []", chair)
        refused("Begins before \"First\" is over", PLEA to "$PLEA\n$early", line = "from = 'event(\"Kit")
    }

    @Test
    fun anObjectionHasAClockAndAnEnd() {
        refused("Give it a deadline", "deadline = 8" to "", "onTimeout = true" to "", line = OBJECTION)
        refused("Silence must not strike", "at = \"Let her\"" to "at = \"Object\"", line = OBJECTION)
        val button = "deadline = 8" to "deadline = 8\npresent = \"tool\"\ntool = \"objection\""
        assertEquals(emptyList(), problems(button))
        val two = "- [ok] Object =>" to "- [ok] Leading => Kit.\n- [ok] Object =>"
        refused("One button cannot", button, two, line = OBJECTION)
        val other = "kind = \"objection\"" to "kind = \"question\""
        refused("Write kind = \"objection\"", button, other, line = "She breathes")
    }

    @Test
    fun aPleaIsAChoiceBetweenPapers() {
        refused("offers only one", "- [ok] The careful one => Kit nods." to "", line = "Which paper")
    }

    @Test
    fun whoSpeaksHasASeat() {
        refused("nell has no seat in this sitting", "who = \"kit\" }]" to "who = \"nell\" }]")
        refused("nell has no seat in this sitting", "by = \"kit\"" to "by = \"nell\"")
    }

    @Test
    fun oneOutcomeIsAlwaysLeftAndNoneIsHidden() {
        refused("still has a condition", LAST to "$LAST, when = \"SIGNED\"")
        refused("won can never be the outcome: one above it", "when = \"PASSED\"" to "when = \"SHOWN\"", line = "won")
        refused("open can never be the outcome: those above it", WON to "when = \"-PASSED\"", line = "open")
        refused("won can never be the outcome", ", when = \"PASSED\"" to "", line = "won")
        refused("No outcome", *DEGREES.map { it to "" }.toTypedArray(), line = "degrees")
    }

    @Test
    fun aPaperIsInHisHandsBeforeTheQuestionIsOver() {
        fun absent(
            paper: String,
            vararg changes: Pair<String, String>,
        ) = refused(
            "asks for $paper, and no road",
            *changes,
            line = "What do you show?",
            code = ProblemCode.STORY_ANSWER_ABSENT,
        )

        val late = "+ P02 | Letter | Came too late."
        absent("pin(P02)", ASKED to "pin(P02))'", "* Kit: \"Sign, please.\"" to "$late\n* Kit: \"Sign, please.\"")
        absent("message(nell, \"I left at ten.\")", ASKED to "message(nell, \"I left\"))'")
        assertEquals(emptyList(), problems(ASKED to "message(nell, \"The light\"))'"), "the table is still open")
    }

    @Test
    fun aRoadKeepsThePromisesOfItsBranches() {
        val known = "? Is it true?\n- [ok] Yes => Nell nods. {KNOWN}\n- [ok] No => Nell waits."
        val again = known.replace("Is it", "Is it still")

        fun played(
            paper: String,
            question: String,
            between: String = "",
        ) = problems(
            PAPER to "$known\n% IF $paper | He has it\n$PAPER\n% END\n$between".trimEnd(),
            TABLE to "% IF $question | She is asked\n$TABLE\n% END",
        ).map { it.code to it.severity }
        val never = listOf(ProblemCode.STORY_ANSWER_ABSENT to Severity.ERROR)
        assertEquals(never, played(paper = "-KNOWN", question = "KNOWN"))
        val some = listOf(ProblemCode.STORY_ANSWER_ABSENT to Severity.WARNING) // whoever says yes at once has no paper
        assertEquals(some, played(paper = "-KNOWN", question = "KNOWN", between = again))
        assertEquals(emptyList(), played(paper = "-KNOWN", question = "-KNOWN"))
        assertEquals(never, played(paper = "KNOWN", question = "-KNOWN", between = again), "a flag is never taken back")
    }

    @Test
    fun aWindowWaitsForSomethingOfThePlayers() {
        val short = "until = 'event(\"Kit: \"Go on" to "until = 'message(nell, \"The light"

        fun never(vararg changes: Pair<String, String>) =
            refused("can never be answered", *changes, line = "What do you show?")
        never(short)
        val light = "10:03 Nell: The light was off."
        never(short, light to "10:03 Nell: It was late.\n$light")
        for (his in listOf("10:03 ME: It was late.", "K | It was [late].")) {
            assertEquals(emptyList(), problems(short, light to "$his\n$light", FLOOR), "the story waits at $his")
        }
    }

    @Test
    fun aWindowDoesNotWaitOnARoadHeIsNotOn() {
        val known = "? Is it true?\n- [ok] Yes => Nell nods. {KNOWN}\n- [ok] No => Nell waits."

        fun played(breath: String) =
            problems(
                PAPER to "$PAPER\n$known",
                TABLE to "% IF KNOWN | She is asked\n$TABLE\n% END",
                BREATH to "% IF $breath | She breathes in\n$BREATH\n% END",
            ).map { it.message.substringBefore(':') }
        assertEquals(emptyList(), played("KNOWN"))
        assertEquals(listOf("This question can never be answered"), played("-KNOWN"))
    }

    @Test
    fun aChainTakesTwoVoices() {
        for (voices in listOf("", ", voices = 1")) {
            val few = CHAIN.first to CHAIN.second.replace(", voices = 2", voices)
            refused("A chain needs voices = 2 or more", CHAINED, few, line = "What do you show?")
        }
        val two = "against(shut, pin(P01))" to "chain(shut, 2, pin(P01), message(nell, \"I closed\"))"
        assertEquals(emptyList(), problems(CHAINED, CHAIN, two))
    }

    /** `chain(..)` refuses such a pair by itself. So the set is put into the pack by hand. */
    @Test
    fun twoVoicesOfOnePersonAreToldToTheWriter() {
        fun warnings(voices: String): List<Problem> {
            val proofs = SetOf(setOf(Target.Pin(PinId("P01")), Target.Message(ThreadId("nell"), "i closed at noon")))
            return changed("P01 = \"kit\"" to voices, CHAINED, CHAIN).taking(Target.Against(ClaimId("shut"), proofs))
        }
        assertEquals(emptyList(), warnings("P01 = \"kit\""))
        val told = warnings("P01 = \"caller\", caller = \"nell\"").single()
        assertEquals(ProblemCode.STORY_PROOF_SAME_SOURCE to Severity.WARNING, told.code to told.severity)
        val both = "counts pin(P01) and message(nell, \"i closed at noon\") as two voices, and both are nell"
        assertContains(told.message, both)
    }

    private companion object {
        const val LAST = "words = \"Put off.\""
        const val WON = "when = \"SHOWN+SIGNED\""
        const val OBJECTION = "She breathes in\", kind"
        const val PLEA = "{ at = \"Which paper do you sign?\", kind = \"plea\" },\n]"
        val DEGREES =
            listOf(
                "{ id = \"lost\", words = \"Lost.\", when = \"PASSED\" },",
                "{ id = \"won\", words = \"Won.\", when = \"SHOWN+SIGNED\" },",
                "{ id = \"open\", words = \"Put off.\" },",
            )
        val CHAINED = "tool = \"exhibit\"" to "tool = \"chain\""
        val CHAIN = "show?\", kind = \"exhibit\"" to "show?\", kind = \"chain\", voices = 2"
        val FLOOR = "floors = [{ from = 'message(nell, \"I closed\")', who = \"kit\" }]" to "floors = []"
        const val PAPER = "+ P01 | Receipt | Stamped at noon."
        const val TABLE =
            "? What do you show?\n- [ok] The receipt => Nell reads it twice. {SHOWN}\n- [x] The door => Nell waits."
        const val BREATH =
            "? She breathes in. Do you let her answer?\n- [ok] Object => Kit nods.\n" +
                "- [ok] Let her => Nell says that it was dark. {PASSED}"
        const val UNTIL = "until = 'event(\"The bench rises\")'"
        const val ASKED = "pin(P01))'"
        val STORY =
            """
            = EP 1 | One | 29 Feb 2028 | A dull loan and a clerk who says that she had closed.
            + P01 | Receipt | Stamped at noon.
            * All rise
            @ Nell
            10:02 Nell: I closed at noon.
            ? What do you show?
            - [ok] The receipt => Nell reads it twice. {SHOWN}
            - [x] The door => Nell waits.
            10:03 Nell: The light was off.
            ? She breathes in. Do you let her answer?
            - [ok] Object => Kit nods.
            - [ok] Let her => Nell says that it was dark. {PASSED}
            * Kit: "Go on."
            10:04 Nell: I left at ten.
            * Kit: "Sign, please."
            ? Which paper do you sign?
            - [ok] The short one => Kit writes. {SIGNED}
            - [ok] The careful one => Kit nods.
            % IF SHOWN+SIGNED | Won
            * Kit: "It stands."
            % END
            % IF PASSED | Lost
            * Kit: "It was dark, she says."
            % END
            * The bench rises
            * The door closes
            ! 10:09 · Chats · One new message.
            """.trimIndent()
        val BINDING =
            """
            [[choice]]
            at = "What do you show?"
            tool = "exhibit"
            present = "tool"
            resolve = "optional"
            until = 'event("Kit: "Go on")'
            [[choice.claim]]
            id = "shut"
            from = 'message(nell, "I closed")'
            [[choice.option]]
            at = "The receipt"
            targets = ['against(shut, pin(P01))']
            [[choice]]
            at = "She breathes in"
            deadline = 8
            [[choice.option]]
            at = "Let her"
            onTimeout = true

            [sittings.first]
            kind = "hearing"
            name = "First"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            voices = { P01 = "kit" }
            seats = [{ who = "kit", role = "Chair", side = "bench" }]
            floors = [{ from = 'message(nell, "I closed")', who = "kit" }]
            degrees = [
              { id = "lost", words = "Lost.", when = "PASSED" },
              { id = "won", words = "Won.", when = "SHOWN+SIGNED" },
              { id = "open", words = "Put off." },
            ]
            moves = [
              { at = "What do you show?", kind = "exhibit", answers = [{ option = "The door", by = "kit", item = "pin(P01)" }] },
              { at = "She breathes in", kind = "objection", strikes = ["Object"] },
              { at = "Which paper do you sign?", kind = "plea" },
            ]
            """.trimIndent()
    }
}
