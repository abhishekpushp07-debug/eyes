package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.performed
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.Kind
import studio.script.model.story.Sitting.MoveKind
import studio.script.model.story.Sitting.Side
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SittingBindingTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val nell = ContactId("nell")

    private fun room(
        sitting: String = SITTING,
        story: String = STORY,
    ) = Room.of(temp.newFolder().toPath(), story, sitting, BINDING)

    private fun day(raw: String) =
        StoryInstant(
            assertNotNull(StoryDate.parse(raw).getOrNull()),
            assertNotNull(StoryClock.parse("06:00").getOrNull()),
        )

    @Test
    fun theWrittenBlockBecomesTheRecordTheEngineReads() {
        val room = room()
        val bound = assertNotNull(room.read().getOrNull())
        val refs = room.episode.sources.refs
        val lines = STORY.trimIndent().lines()

        fun pc(start: String) = refs.indexOfFirst { it.line == lines.indexOfFirst { row -> start in row }.inc() }
        val expected =
            Sitting(
                name = "First sitting",
                kind = Kind.HEARING,
                from = pc("All rise"),
                until = pc("The bench rises"),
                seats =
                    listOf(
                        Sitting.Seat(ContactId("kit"), "Chair", Side.BENCH, names = listOf("Kit")),
                        Sitting.Seat(nell, "Witness", Side.THEIRS, "P-", listOf("Nell", "Miss N")),
                    ),
                moves =
                    listOf(
                        Sitting.Move(FIRST, MoveKind.CHAIN, voices = PAIR),
                        Sitting.Move(
                            ask = SECOND,
                            kind = MoveKind.OBJECTION,
                            strikes = listOf(FIRST),
                            answers = listOf(Sitting.Answer(SECOND, nell, Target.File(AssetId("receipt")))),
                        ),
                    ),
                degrees =
                    listOf(
                        Sitting.Degree("won", "The claim stands.", FlagExpr.parse("SHOWN-LATE").getOrNull()),
                        Sitting.Degree("open", "Put off."),
                    ),
                floors = listOf(Sitting.Floor(pc("I closed"), nell)),
                custody = Sitting.Custody(nell, day("29 Feb 2028"), day("1 Mar 2028")),
                voices = mapOf("P01" to "kit"),
            )
        assertEquals("first", bound.id)
        assertEquals(expected, bound.sitting)
        assertTrue(room.episode.pack.ops[bound.sitting.from] is Op.Narrate)
    }

    @Test
    fun aSittingOnlyGivesItsQuestionsTheirTool() {
        val room = room()
        val pack = room.episode.pack
        val before = pack.encode().decodeToString()
        val played = assertNotNull(room.read().getOrNull()).sitting.performed(pack.interactions)
        assertEquals(before, pack.encode().decodeToString())
        assertEquals(listOf("chain", "objection", null), played.map { it.tool })
        val shown = listOf(Presentation.TOOL, Presentation.TOOL, Presentation.CARD)
        assertEquals(shown, played.map { it.present })
        for ((question, plain) in played.zip(pack.interactions)) {
            assertEquals(
                plain,
                with(question) {
                    InteractionDef(plain.present, plain.tool, resolve, prompt, anchor, options, closesAt)
                },
            )
        }
    }

    @Test
    fun theWritersOwnToolStays() {
        val room = room()
        val sitting = assertNotNull(room.read().getOrNull()).sitting
        val first =
            room.episode.pack.interactions
                .first()
        val cross =
            with(first) { InteractionDef(Presentation.TOOL, "cross", resolve, prompt, anchor, options, closesAt) }
        assertEquals(cross, sitting.performed(listOf(cross)).single())
    }

    @Test
    fun aMistakeIsNamedAtTheBlockWithTheWayOut() {
        val wrong =
            listOf(
                Triple("All rise", "All sit", listOf("The sitting, from", "Anchor not found")),
                Triple(
                    "who = \"kit\"",
                    "who = \"kat\"",
                    listOf("A seat, who", "no", "kat", "Known are ash, nell, kit"),
                ),
                Triple("What do you show?", "What else?", listOf("A move", "Anchor not found")),
                Triple(
                    "side = \"bench\"",
                    "side = \"judge\"",
                    listOf("The seat of kit needs side", "bench, ours, theirs, witness"),
                ),
                Triple(
                    "strikes = [\"Two\"]",
                    "strikes = [\"Three\"]",
                    listOf("\"Three\" must begin exactly one option"),
                ),
                Triple("SHOWN-LATE", "SHOWN-NEVER", listOf("The degree won", "NEVER", "no option sets")),
                Triple("file(receipt)", "file(letter)", listOf("Unknown paper file(letter)", "file(receipt)")),
                Triple("P01 = \"kit\"", "P09 = \"kit\"", listOf("voices: P09 is no pin")),
                Triple("since = \"29 Feb 2028 06:00\"", "since = \"Tuesday\"", listOf("custody, since", "29 Feb 2028")),
                Triple(
                    "The bench rises",
                    "Kit: \"Sit down",
                    listOf("until must come after from"),
                ),
            )
        for ((right, mistake, words) in wrong) {
            assertContains(SITTING, right)
            val text = SITTING.replace(right, mistake)
            val problem = room(text).read().problemsOrEmpty().firstOrNull()
            assertNotNull(problem, mistake)
            assertEquals(OPENING_LINE, problem.ref?.line, mistake)
            for (word in words) assertContains(problem.message, word)
        }
    }

    @Test
    fun everyMistakeOfOneBlockIsToldAtOnce() {
        val text = SITTING.replace("who = \"kit\"", "who = \"kat\"").replace("What do you show?", "What else?")
        assertEquals(PAIR, room(text).read().problemsOrEmpty().size)
    }

    @Test
    fun aProofIsNoExhibit() {
        val proof =
            STORY
                .replace(
                    "- [ok] The receipt",
                    "- [pin P01] The receipt",
                ).replace("- [x] The door", "- [ok] The door")
        val problem = room(story = proof).read().problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_SITTING_INVALID, problem.code)
        assertContains(problem.message, "name the papers as targets")
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val PAIR = 2
        const val OPENING_LINE = 3

        const val STORY = """
            = EP 1 | One | 29 Feb 2028 | A dull loan and a clerk who says that she had closed.
            * 09:58 · You are at Room One · two chairs
            + P01 | Receipt | Stamped at noon.
            * Kit: "Sit down, please."
            * All rise
            @ Nell
            10:02 Nell: I closed at noon.
            ? What do you show?
            - [ok] The receipt => Nell reads it twice. {SHOWN}
            - [x] The door => Nell waits.
            ? She breathes in. Do you let her answer?
            - [ok] Two at once => Kit nods.
            - [ok] Let her => Nell puts a receipt on the table. {LATE}
            ? Is that all?
            - [ok] Yes => Kit writes.
            % IF SHOWN-LATE | Quiet
            10:06 Nell: I have nothing to add.
            % END
            * The bench rises
            ! 10:09 · Chats · One new message.
            """
        const val BINDING = """
            [[doc]]
            id = "receipt"
            template = "plain"
            pages = ["Noon"]
            [[choice]]
            at = "She breathes in"
            deadline = 8
            [[choice.option]]
            at = "Let her"
            onTimeout = true
            """
        const val SITTING = """
            # A comment, so that the block does not begin on the first line.

            [[sitting]]
            id = "first"
            kind = "hearing"
            name = "First sitting"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            custody = { who = "nell", since = "29 Feb 2028 06:00", until = "1 Mar 2028 06:00" }
            [[sitting.seat]]
            who = "kit"
            role = "Chair"
            side = "bench"
            [[sitting.seat]]
            who = "nell"
            role = "Witness"
            side = "theirs"
            mark = "P-"
            [[sitting.floor]]
            from = 'message(nell, "I closed")'
            who = "nell"
            [[sitting.move]]
            at = "What do you show?"
            kind = "chain"
            [[sitting.move]]
            at = "She breathes in"
            kind = "objection"
            strikes = ["Two"]
            [[sitting.move.answer]]
            option = "Let her"
            by = "nell"
            item = "file(receipt)"
            [[sitting.degree]]
            id = "won"
            words = "The claim stands."
            when = "SHOWN-LATE"
            [[sitting.degree]]
            id = "open"
            words = "Put off."
            [sitting.voices]
            P01 = "kit"
            """
    }
}
