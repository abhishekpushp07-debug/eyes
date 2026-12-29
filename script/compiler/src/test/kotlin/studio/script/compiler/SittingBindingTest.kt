package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind
import studio.script.model.story.Sitting.Side
import studio.script.model.story.StoryLine
import studio.script.model.story.option
import studio.script.model.story.question
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the writer types under `[sittings.first]`, and how he hears of every mistake in it. */
internal class SittingBindingTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val nell = ContactId("nell")

    private fun room(
        sitting: String = SITTING,
        story: String = STORY,
    ) = Room.of(temp.newFolder().toPath(), story, BINDING + sitting)

    private fun day(raw: String) =
        StoryInstant(
            assertNotNull(StoryDate.parse(raw).getOrNull()),
            assertNotNull(StoryClock.parse("06:00").getOrNull()),
        )

    @Test
    fun theWrittenRowsAreTheRecordTheEngineReads() {
        val room = room()
        assertEquals(emptyList(), room.problems)

        fun line(words: String) = StoryLine(SeasonId("s1"), EPISODE, room.pc(words))
        val expected =
            Sitting(
                name = "First sitting",
                kind = Sitting.Kind.HEARING,
                from = line("All rise"),
                until = line("The bench rises"),
                seats =
                    listOf(
                        Sitting.Seat(ContactId("kit"), "Chair", Side.BENCH),
                        Sitting.Seat(nell, "Witness", Side.THEIRS, "P-"),
                    ),
                moves =
                    listOf(
                        Sitting.Move(line("What do you show?"), MoveKind.EXHIBIT),
                        Sitting.Move(
                            at = line("She breathes in"),
                            kind = MoveKind.OBJECTION,
                            strikes = listOf("Two"),
                            answers = listOf(Sitting.Answer("Let her", nell, Target.File(AssetId("receipt")))),
                        ),
                    ),
                degrees =
                    listOf(
                        Sitting.Degree("won", "The claim stands.", FlagExpr.parse("SHOWN-LATE").getOrNull()),
                        Sitting.Degree("open", "Put off."),
                    ),
                floors = listOf(Sitting.Floor(line("I closed"), nell)),
                custody = Sitting.Custody(nell, day("29 Feb 2028"), day("1 Mar 2028")),
                voices = mapOf("P01" to "kit"),
            )
        assertEquals(mapOf("first" to expected), room.sittings)
        val questions = room.pack.interactions
        assertEquals(listOf(FIRST, SECOND), expected.moves.map { room.pack.question(it) })
        assertEquals(listOf(FIRST, SECOND), listOf("Two", "Let her").map(questions[SECOND]::option))
        assertNull(questions[FIRST].option("The "), "two options begin like this")
    }

    private fun bytes(pack: EpisodePack) = CanonicalJson.encode(EpisodePack.serializer(), pack).decodeToString()

    @Test
    fun aSittingChangesNothingThatIsPlayed() {
        val bound = room().pack
        val plain = room(sitting = "").pack
        // Without the table nothing is left of it, not in one byte. Its own hash is part of the header.
        assertEquals(bytes(plain.withTables(emptyMap())), bytes(bound.withTables(emptyMap())))
    }

    @Test
    fun aMistakeIsNamedAtItsLineWithTheWayOut() {
        for ((right, mistake, words) in WRONG) {
            assertContains(SITTING, right)
            val text = BINDING + SITTING.replace(right, mistake)
            val line = text.lines().indexOfFirst { mistake in it }.inc()
            val problem = room(SITTING.replace(right, mistake)).problems.firstOrNull { words in it.message }
            assertEquals(
                line,
                assertNotNull(problem, "$mistake: ${room(SITTING.replace(right, mistake)).problems}").ref?.line,
                mistake,
            )
        }
    }

    @Test
    fun aVoiceIsAPersonOrAPaper() {
        for (voices in listOf("caller = \"P01\"", "hidden = \"kit\"")) {
            assertEquals(emptyList(), room(SITTING.replace("P01 = \"kit\"", voices)).problems, voices)
        }
    }

    @Test
    fun everyMistakeOfASittingIsToldAtOnce() {
        val text = SITTING.replace("who = \"kit\"", "who = \"kat\"").replace("What do you show?", "What else?")
        assertEquals(TWO, room(text).problems.size)
    }

    /** The testimony comes as messages. Without an anchor among them the record of this very story stayed empty. */
    @Test
    fun aConversationWithoutAnAnchorIsNotOnTheRecord() {
        val floor = "[{ from = 'message(nell, \"I closed\")', who = \"nell\" }]"
        val bare = SITTING.replace(floor, "[]").substringBefore("[[sittings.first.moves]]") + "moves = []"
        val told = room(bare).problems.single()
        assertEquals(Severity.WARNING, told.severity)
        assertContains(told.message, "not on the record: \"First sitting\" has nothing in this conversation")
        assertEquals("10:02 Nell: I closed at noon.", STORY.lines()[assertNotNull(told.ref).line.dec()])
        assertEquals(emptyList(), room(bare.replace("floors = []", "floors = $floor")).problems)
        assertEquals(emptyList(), room(bare.replace("side = \"theirs\"", "side = \"ours\"")).problems, "his own side")
    }

    @Test
    fun aQuotationWithoutANameIsNotOnTheRecord() {
        fun told(
            line: String,
            beat: String,
        ): List<String> {
            val problems = room(story = STORY.replace(line, beat)).problems
            assertTrue(problems.all { it.severity == Severity.WARNING && it.ref?.file?.endsWith("e1.story") == true })
            return problems.map { it.message.substringBefore(" is not") }
        }
        val rise = "* All rise"
        for (heard in listOf(
            "Kit: \"Begin.\" He waits.",
            "A pause. Kit: \"Begin.\"",
            "You: \"I am here.\"",
            "\"And slowly.\"",
        )) {
            assertEquals(emptyList(), told(rise, "$rise\n* $heard"), heard)
        }
        assertEquals(listOf("\"closed\""), told(rise, "$rise\n* Kit: \"Begin.\" The sign says \"closed\"."))
        assertEquals(listOf("\"begin\""), told(rise, "$rise\n* He turns to Kit: \"begin\"."))
        assertEquals(listOf("\"again\""), told("=> Kit writes.", "=> Kit writes and says \"again\"."))
        assertEquals(emptyList(), told(rise, "* The sign says \"closed\".\n$rise"), "before it begins")
    }

    @Test
    fun aProofIsNoExhibit() {
        val proof =
            STORY
                .replace("- [ok] The receipt", "- [pin P01] The receipt")
                .replace("- [x] The door", "- [ok] The door")
        val binding = BINDING.replace("tool = \"exhibit\"", "").replace("present = \"tool\"", "")
        val room = Room.of(temp.newFolder().toPath(), proof, binding + SITTING)
        assertContains(room.problems.joinToString { it.message }, "[pin] options are a proof in a chat")
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val TWO = 2
        const val EPISODE = 1

        val WRONG =
            listOf(
                Triple("All rise", "All sit", "Anchor not found"),
                Triple("who = \"kit\"", "who = \"kat\"", "This title has no 'kat'. Did you mean 'kit'"),
                Triple("What do you show?", "What else?", "Anchor not found"),
                Triple("side = \"bench\"", "side = \"judge\"", "one of bench, ours, theirs, witness"),
                Triple("\"Two\"", "\"Three\"", "\"Three\" must begin exactly one option of \"She breathes in"),
                Triple("option = \"Let her\"", "option = \"Leave\"", "\"Leave\" must begin exactly one option"),
                Triple("SHOWN-LATE", "SHOWN-NEVER", "This title has no 'NEVER'"),
                Triple("file(receipt)", "file(letter)", "Such an answer looks like file(receipt)"),
                Triple("P01 = \"kit\"", "P09 = \"kit\"", "P09 is no pin, no file and no unknown number"),
                Triple(
                    "P01 = \"kit\"",
                    "P01 = \"kat\"",
                    "P01 speaks as kat, which is no contact and no paper. Known are ash, nell",
                ),
                Triple("29 Feb 2028, 06:00", "Tuesday", "Expected"),
                Triple("29 Feb 2028", "2 Mar 2028", "Custody ends before it begins"),
                Triple("The bench rises", "Kit: \"Sit down", "until is the first line that no longer belongs to it"),
                Triple(
                    "until = 'event(\"The bench",
                    "until = 'event(\"All rise\")' #",
                    "until is the first line that no longer",
                ),
                Triple("at = \"She breathes in\"", "at = 'event(\"Kit: \"Sit\")'", "at is the start of a question"),
                Triple("kind = \"exhibit\"", "kind = \"plea\"", "opens the table of exhibit. Write kind = \"exhibit\""),
                Triple(
                    "kind = \"objection\"",
                    "kind = \"exhibit\" # no table",
                    "Write present = \"tool\", tool = \"exhibit\" at its [[choice]]",
                ),
                Triple("kind = \"exhibit\"", "kind = \"chain\"", "tool = \"chain\" at its [[choice]]"),
                Triple("name =", "nmae =", "Did you mean 'name'"),
            )
        val STORY =
            """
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
            * 10:07 · The bench rises
            ! 10:09 · Chats · One new message.
            """.trimIndent()
        val BINDING =
            """
            [[doc]]
            id = "receipt"
            template = "plain"
            pages = ["Noon"]
            [[choice]]
            at = "What do you show?"
            present = "tool"
            tool = "exhibit"
            [[choice.claim]]
            id = "shut"
            from = 'message(nell, "I closed")'
            [[choice.option]]
            at = "The receipt"
            targets = ["against(shut, pin(P01))"]
            [[choice]]
            at = "She breathes in"
            deadline = 8
            [[choice.option]]
            at = "Let her"
            onTimeout = true

            """.trimIndent()
        val SITTING =
            """

            [sittings.first]
            name = "First sitting"
            kind = "hearing"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            custody = { who = "nell", since = "29 Feb 2028, 06:00", until = "1 Mar 2028, 06:00" }
            voices = { P01 = "kit" }
            seats = [
              { who = "kit", role = "Chair", side = "bench" },
              { who = "nell", role = "Witness", side = "theirs", mark = "P-" },
            ]
            floors = [{ from = 'message(nell, "I closed")', who = "nell" }]
            degrees = [
              { id = "won", words = "The claim stands.", when = "SHOWN-LATE" },
              { id = "open", words = "Put off." },
            ]

            [[sittings.first.moves]]
            at = "What do you show?"
            kind = "exhibit"

            [[sittings.first.moves]]
            at = "She breathes in"
            kind = "objection"
            strikes = ["Two"]
            answers = [{ option = "Let her", by = "nell", item = "file(receipt)" }]
            """.trimIndent()
    }
}
