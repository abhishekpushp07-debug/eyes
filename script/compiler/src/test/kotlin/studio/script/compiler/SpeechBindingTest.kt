package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.script.model.ir.Presentation
import studio.script.model.story.Speech
import studio.script.model.story.Speeches
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What the writer types under `[speeches.closing]`, and how he hears of every breath that would let the player down. */
internal class SpeechBindingTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** The good evening with some of its words changed, in the script or beside it. */
    private fun room(vararg changes: Pair<String, String>): Room {
        for ((old) in changes) assertContains(STORY + BINDING, old)

        fun String.with() = changes.fold(this) { text, (old, new) -> text.replaceFirst(old, new) }
        return Room.of(temp.newFolder().toPath(), STORY.with(), BINDING.with())
    }

    /** One fault and no other, at the breath or the key it names. */
    private fun refused(
        words: String,
        vararg changes: Pair<String, String>,
        at: String = "breaths",
    ) {
        val room = room(*changes)
        val problem = assertNotNull(room.problems.singleOrNull(), "$words: ${room.faults()}")
        assertContains(problem.message, words)
        val binding = changes.fold(BINDING) { text, (old, new) -> text.replaceFirst(old, new) }
        assertContains(binding.lines()[assertNotNull(problem.ref).line.dec()], at)
    }

    @Test
    fun threeBreathsOfFourPointsAreOneSpeech() {
        val room = room()
        assertEquals("", room.faults())
        val breaths = BREATHS.map { StoryLine(SeasonId("s1"), FIRST, room.pc(it)) }
        val paper = Statement.Paper(AssetId("closing"), "Closing words", ContactId("ash"), listOf("First sitting"))
        val expected = mapOf("closing" to Speech("Closing words", breaths, paper))
        assertEquals(expected, Speeches.TABLE.of(room.pack))
        val asked = room.pack.interactions.take(BREATHS.size)
        assertEquals(List(BREATHS.size) { Presentation.CARD }, asked.map { it.present }, "ordinary questions")
    }

    /** Whoever plays without the card is asked the same, and an evening that has begun goes on when the table changes. */
    @Test
    fun theTableChangesNothingOfTheEvening() {
        val plain = room(TABLE to "").pack.withHashes()
        val bound = room().pack.withHashes()
        assertEquals(plain.header.structureHash, bound.header.structureHash)
        assertEquals(plain.direction.toMap(), bound.direction - Speeches.TABLE.name)
    }

    @Test
    fun theExampleOfThePageForWritersCompiles() {
        val page = Fixtures.read("docs/bindings/speeches.md")
        val example = page.substringAfter("```toml\n").substringBefore("```")
        val room = Room.of(temp.newFolder().toPath(), STORY, example)
        assertEquals("", room.faults())
        assertEquals(
            BREATHS.size,
            Speeches.TABLE
                .of(room.pack)
                ?.get("closing")
                ?.breaths
                ?.size,
        )
    }

    @Test
    fun nobodyElseAsksHimAnythingWhileHeHasTheFloor() {
        val asked = "* Kit: \"Go on.\"\n? Is it yours?\n- [ok] Yes => Kit writes."
        refused("\"Is it yours?\" is asked between this breath and the one before", "* Kit: \"Go on.\"" to asked)
        assertEquals("", room("* Kit: \"Go on.\"" to "* Kit: \"Go on.\"\n* Nell closes the window.").faults())
        val before = "? You have the floor."
        assertEquals("", room(before to "? Ready?\n- [ok] Yes => Kit nods.\n$before").faults())
    }

    @Test
    fun aPointOnHisCardStaysThereUntilHeSaysIt() {
        val lamp = "- [ok] The lamp => Kit looks up."
        val last = "- [ok] The hatch was shut => Kit: \"By whom?\""
        val nod = "- [ok] The hatch was shut => Kit nods."
        refused("\"The lamp\" is on his card, and this breath has no such option", nod to "$nod\n$lamp")
        refused(
            "\"The lamp\" is on his card",
            "- [ok] The book was wet => Nell" to "$lamp\n- [ok] The book was wet => Nell",
        )
        assertEquals(
            "",
            room(last to "$last\n$lamp").faults(),
            "the room can hand him a new one, up to the last breath",
        )
        val rows = LIST to LIST.replace("[", "[\n  ").replace(", ", ",\n  ")
        refused("\"The lamp\" is on his card", rows, nod to "$nod\n$lamp", at = "\"And then?\"")
        refused("\"The hatch was shot\" is on his card", nod to "- [ok] The hatch was shot => Kit nods.")
        refused("\"The hatch was shut\" is on his card", last to "- [ok] The hatch was shot => Kit: \"By whom?\"")
        refused("\"The hatch was shut\" stands twice", nod to "$nod\n$nod")
    }

    @Test
    fun everyBreathEndsAndTheSilenceIsAnAnswer() {
        refused("This breath never ends", "deadline = 10\n$SILENT" to "")
        refused(
            "Mark the option that comes when the time is over",
            "deadline = 10\n$SILENT" to "deadline = 10\n",
            at = "[[choice]]",
        )
        // One fault, one sentence: the question says it already, whether it is a breath or not.
        val never = "onTimeout needs one option and a deadline"
        refused(never, "deadline = 10\n$SILENT" to SILENT, at = "[[choice]]")
        val other = "- [ok] Say nothing => Kit waits a" to "- [ok] Look down => Kit waits a"
        val quiet = "deadline = 10\n$SILENT" to "deadline = 10\n${SILENT.replace("Say nothing", "Look down")}"
        assertEquals("", room(other, quiet).faults(), "the silence may have other words, for it is no point")
        val both = "- [ok] Say nothing => Kit nods.\n- [ok] Look down => Kit waits a"
        refused(
            "\"Say nothing\" is a point here, and in this speech it is also what he says when",
            other.copy(second = both),
            quiet,
        )
    }

    @Test
    fun aSpeechIsARunOfQuestionsInTheOrderOfTheScript() {
        refused("One breath is a question", LIST to "breaths = [\"You have the floor.\"]")
        refused("comes before the one above it", LIST to "breaths = [\"And then?\", \"You have the floor.\"]")
        refused("comes before the one above it", LIST to LIST.replace("And then?", "You have the floor."))
        refused("This line asks nothing", "\"And then?\"" to "'event(\"Kit: \"Go on\")'")
        refused("Anchor not found", "\"And then?\"" to "\"And than?\"")
        refused("opens something else", "deadline = 10" to "deadline = 10\npresent = \"tool\"\ntool = \"objection\"")
    }

    /** The card says how often he can speak. Two breaths that shut each other out would make that a lie. */
    @Test
    fun theCardCountsOnlyBreathsHeCanHave() {
        val both = "% IF WET | Wet\n? And then?" to "% END\n* Kit: \"Hm.\"\n% IF -WET | Dry"
        val sorry = "Kit: \"I am sorry.\"" to "Kit: \"I am sorry.\" {WET}"
        val room = room(sorry, "? And then?" to both.first, "* Kit: \"Hm.\"" to both.second, LAST to "$LAST\n% END")
        assertContains(room.faults(), "No road has both this breath and the ones before")
        val early =
            room(
                sorry,
                "? Anything else?" to "% IF -WET | He may go on\n? Anything else?",
                LAST to "$LAST\n% END",
            )
        assertEquals("", early.faults(), "the story may take the floor from him")
    }

    @Test
    fun aBreathHasOneSpeechAndAPaperOneName() {
        val second = TABLE.replace("speeches.closing", "speeches.again").replace("id = \"closing\"", "id = \"again\"")
        val twice = room(TABLE to "$TABLE\n$second")
        assertEquals("This breath belongs to another speech already. Leave it to one of the two", twice.faults())
        val form = FormRoom.FORM.replace("id = \"first\"", "id = \"closing\"")
        val signs = "\n" + FormRoom.answers() + form
        val asks =
            "* The bench rises" to
                "* The bench rises\n? Write it down.\n- [x] A letter => Kit nods.\n- [ok] You sign => Kit nods."
        refused(
            "Another paper of this evening is called \"closing\" too",
            asks,
            TABLE to "$TABLE$signs\n",
            at = "paper",
        )
    }

    internal companion object {
        private const val FIRST = 1
        private val BREATHS = listOf("You have the floor.", "And then?", "Anything else?")
        private const val LIST = "breaths = [\"You have the floor.\", \"And then?\", \"Anything else?\"]"
        private const val LAST = "- [ok] Say nothing => It is so quiet that the lamp can be heard."
        private const val SILENT = "[[choice.option]]\nat = \"Say nothing\"\nonTimeout = true\n"
        val STORY =
            """
            = EP 1 | One | 29 Feb 2028 | A borrowed key and a room that listens.
            * 09:58 · You are at Room One · two chairs
            * Kit: "Sit down, please."
            ? You have the floor.
            - [ok] The book was wet => Ash: "The book was wet." · Kit: "I am sorry."
            - [ok] She kept the key => Nell shuts her eyes.
            - [ok] The hatch was shut => Kit nods.
            - [ok] It cost ninety => Kit writes.
            - [ok] Say nothing => Kit waits a little longer.
            * Kit: "Go on."
            ? And then?
            - [ok] The book was wet => Nell looks at the book.
            - [ok] She kept the key => Nell shuts her eyes.
            - [ok] The hatch was shut => Kit nods.
            - [ok] It cost ninety => Kit writes.
            - [ok] Say nothing => Kit waits.
            * Kit: "Hm."
            ? Anything else?
            - [ok] The book was wet => Nell: "It was."
            - [ok] She kept the key => Nell shuts her eyes.
            - [ok] The hatch was shut => Kit: "By whom?"
            - [ok] It cost ninety => Kit writes.
            - [ok] Say nothing => It is so quiet that the lamp can be heard.
            * The bench rises
            ! 10:09 · Chats · One new message.
            """.trimIndent()

        private val TABLE =
            """
            [speeches.closing]
            name = "Closing words"
            $LIST
            paper = { id = "closing", title = "Closing words", by = "ash", head = ["First sitting"] }

            """.trimIndent()
        val BINDING =
            TABLE + BREATHS.joinToString("") { "[[choice]]\nat = \"$it\"\ndeadline = 10\n$SILENT" }
    }
}
