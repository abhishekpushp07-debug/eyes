package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.bind.SittingScope
import studio.script.compiler.check.SittingCheck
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

    private fun check(
        room: Room,
        scope: SittingScope = room.scope,
    ): List<Problem> = SittingCheck(scope).check(room.blocks.map { assertNotNull(room.read(it).getOrNull()) })

    /** One change to the good episode, wherever its words stand. */
    private fun changed(vararg changes: Pair<String, String>): Room {
        for ((old, _) in changes) assertContains(STORY + SITTING + BINDING, old)

        fun String.with() = changes.fold(this) { text, (old, new) -> text.replace(old, new) }
        return Room.of(temp.newFolder().toPath(), STORY.with(), SITTING.with(), BINDING.with())
    }

    private fun refused(
        sentence: String,
        vararg changes: Pair<String, String>,
        code: ProblemCode = ProblemCode.BIND_SITTING_INVALID,
    ) {
        val problem = check(changed(*changes)).single()
        assertContains(problem.message, sentence)
        assertEquals(code to Severity.ERROR, problem.code to problem.severity)
        assertEquals("e1.sitting.toml", problem.ref?.file)
    }

    @Test
    fun aGoodSittingPassesWithoutAWord() {
        assertEquals(emptyList(), check(changed()))
        val title = Fixtures.repoRoot().resolve("titles/_fixtures/p70")
        assertEquals(emptyList(), check(Room(title)) + check(Room(title, SECOND)))
    }

    @Test
    fun aMoveStandsInItsSitting() {
        refused(
            "\"Which paper do you sign?\" is asked outside the sitting",
            UNTIL to UNTIL.replace("The bench rises", "Kit: \"Sign, please"),
        )
    }

    @Test
    fun twoSittingsShareNoLine() {
        val second =
            """
            [[sitting]]
            id = "second"
            kind = "hearing"
            name = "Second"
            from = 'event("Kit: \"Sign, please")'
            until = 'event("The door")'
            [[sitting.degree]]
            id = "over"
            words = "Over."
            """.trimIndent().replace("\\\"", "\"")
        refused("second begins before first is over", END to "$END\n$second")
        val after = second.replace("Kit: \"Sign, please", "The bench rises")
        assertEquals(emptyList(), check(changed(END to "$END\n$after")))
    }

    @Test
    fun anObjectionHasAClockAndAnEnd() {
        refused("Give it a deadline", "deadline = 8" to "", "onTimeout = true" to "")
        refused("Say what happens when it passes", "onTimeout = true" to "")
        refused("Silence must not strike", "at = \"Let her\"" to "at = \"Object\"")
    }

    @Test
    fun aPleaIsAChoiceBetweenPapers() {
        refused("offers only one", "- [ok] The careful one => Kit nods." to "")
    }

    @Test
    fun whoSpeaksHasASeat() {
        refused("nell gets the floor and has no seat", FLOOR to FLOOR.replace("kit", "nell"))
        refused("nell answers with a paper and has no seat", "by = \"kit\"" to "by = \"nell\"")
    }

    @Test
    fun oneOutcomeIsAlwaysLeftAndNoneIsHidden() {
        refused("open is the last outcome and still has a condition", LAST to "$LAST\nwhen = \"SIGNED\"")
        refused("won can never be the outcome: one above it", "when = \"PASSED\"" to "when = \"SHOWN\"")
        refused("open can never be the outcome: those above it", "when = \"SHOWN+SIGNED\"" to "when = \"-PASSED\"")
        val first = check(changed("when = \"PASSED\"" to "")).map { it.message.substringBefore(" can") }
        assertEquals(listOf("first: won"), first)
    }

    @Test
    fun aPaperIsInHisHandsBeforeTheQuestionIsOver() {
        fun absent(
            paper: String,
            vararg changes: Pair<String, String>,
        ) = refused("asks for $paper, and no road", *changes, code = ProblemCode.STORY_ANSWER_ABSENT)

        val late = "+ P02 | Letter | Came too late."
        absent("pin(P02)", ASKED to "pin(P02))'", "* Kit: \"Sign, please.\"" to "$late\n* Kit: \"Sign, please.\"")
        absent("message(nell, \"I left at ten.\")", ASKED to "message(nell, \"I left\"))'")
        assertEquals(emptyList(), check(changed(ASKED to "message(nell, \"The light\"))'")), "the table is still open")
    }

    @Test
    fun aRoadKeepsThePromisesOfItsBranches() {
        val known = "? Is it true?\n- [ok] Yes => Nell nods. {KNOWN}\n- [ok] No => Nell waits."
        val again = known.replace("Is it", "Is it still")

        fun played(
            paper: String,
            question: String,
            between: String = "",
        ) = check(
            changed(
                PAPER to "$known\n% IF $paper | He has it\n$PAPER\n% END\n$between".trimEnd(),
                TABLE to "% IF $question | She is asked\n$TABLE\n% END",
            ),
        ).map { it.code }
        val never = listOf(ProblemCode.STORY_ANSWER_ABSENT)
        assertEquals(never, played(paper = "-KNOWN", question = "KNOWN"))
        assertEquals(emptyList(), played(paper = "-KNOWN", question = "KNOWN", between = again))
        assertEquals(emptyList(), played(paper = "-KNOWN", question = "-KNOWN"))
        assertEquals(never, played(paper = "KNOWN", question = "-KNOWN", between = again), "a flag is never taken back")
    }

    @Test
    fun aWindowWaitsForSomethingOfThePlayers() {
        refused(
            "\"What do you show?\" can never be answered",
            "until = 'event(\"Kit: \"Go on" to "until = 'message(nell, \"The light",
        )
    }

    /** The table of a chain comes with S01's head. Until then its sets are put into the pack by hand. */
    @Test
    fun twoVoicesOfOnePersonAreToldToTheWriter() {
        fun warnings(voices: String): List<Problem> {
            val room = changed("P01 = \"kit\"" to voices)
            val proofs = setOf(Target.Pin(PinId("P01")), Target.Message(ThreadId("nell"), "i closed at noon"))
            return check(room, room.taking(Target.Against(ClaimId("shut"), SetOf(proofs))))
        }
        assertEquals(emptyList(), warnings("P01 = \"kit\""))
        val told = warnings("P01 = \"caller\"\ncaller = \"nell\"").single()
        assertEquals(ProblemCode.STORY_PROOF_SAME_SOURCE to Severity.WARNING, told.code to told.severity)
        assertContains(
            told.message,
            "counts pin(P01) and message(nell, \"i closed at noon\") as two voices, and both are nell",
        )
    }

    private companion object {
        const val SECOND = 2
        const val LAST = "words = \"Put off.\""
        const val END = "P01 = \"kit\""
        const val PAPER = "+ P01 | Receipt | Stamped at noon."
        const val TABLE =
            "? What do you show?\n- [ok] The receipt => Nell reads it twice. {SHOWN}\n- [x] The door => Nell waits."
        const val UNTIL = "until = 'event(\"The bench rises\")'"
        const val ASKED = "pin(P01))'"
        const val FLOOR = "who = \"kit\" # floor"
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
            """.trimIndent()
        val SITTING =
            """
            [[sitting]]
            id = "first"
            kind = "hearing"
            name = "First"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            [[sitting.seat]]
            who = "kit" # seat
            role = "Chair"
            side = "bench"
            [[sitting.floor]]
            from = 'message(nell, "I closed")'
            who = "kit" # floor
            [[sitting.move]]
            at = "What do you show?"
            kind = "exhibit"
            [[sitting.move.answer]]
            option = "The door"
            by = "kit"
            item = "pin(P01)"
            [[sitting.move]]
            at = "She breathes in"
            kind = "objection"
            strikes = ["Object"]
            [[sitting.move]]
            at = "Which paper do you sign?"
            kind = "plea"
            [[sitting.degree]]
            id = "lost"
            words = "Lost."
            when = "PASSED"
            [[sitting.degree]]
            id = "won"
            words = "Won."
            when = "SHOWN+SIGNED"
            [[sitting.degree]]
            id = "open"
            words = "Put off."
            [sitting.voices]
            P01 = "kit"
            """.trimIndent()
    }
}
