package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.FlagId
import studio.kernel.Severity
import studio.kernel.SourceRef
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The desk shows a road only if the player has in his hands by then what each answer on it points at. */
@Suppress("MagicNumber")
internal class DeskHandTest {
    @get:Rule val home = TemporaryFolder()

    /** Only whoever has shown the list hears the line, and the list comes after the question. */
    @Test
    fun aRoadThatNeedsWhatHeDoesNotHaveYetIsNoRoad() {
        val desk = desk(FIRST, opens = "Nell sent a document")
        for (words in listOf("- [ok] The list", "10:05 Nell")) {
            assertEquals(DeskRoad.NONE, desk.to(desk.line(words)), words)
            assertTrue(desk.frame.journal.isEmpty(), words)
            assertEquals(desk.line("- [ok] The list"), desk.lacking(desk.line(words)), words)
        }
        assertEquals(DeskRoad.THERE, desk.to(desk.line("10:10 Nell")))
        // From behind the question the desk looks again from the first line on, with what he had there.
        val stood = desk.frame.journal
        assertEquals(DeskRoad.NONE, desk.to(desk.line("10:05 Nell")))
        assertEquals(stood, desk.frame.journal)
    }

    @Test
    fun theDeskNamesTheAnswerThatHeCannotGiveYet() {
        val late = desk(FIRST, opens = "Nell sent a document")
        assertEquals(DeskRoad.THERE, late.to(late.line("? SHOW")))
        assertEquals(listOf(late.line("- [ok] The list")), late.shut)
        assertTrue(late.frame.moves.none { it.label == "The list" })
        val early = desk(FIRST, opens = "Nell sent a photo")
        assertEquals(DeskRoad.THERE, early.to(early.line("? SHOW")))
        assertEquals(emptyList(), early.shut)
        assertTrue(early.frame.moves.any { it.label == "The list" })
    }

    /** With the very first line, or behind his first answer. Between that and the question he sends a message. */
    @Test
    fun theSameRoadIsThereWhenTheListCameBefore() {
        for (opens in listOf("Nell sent a sketch", "Nell sent a photo")) {
            val desk = desk(FIRST, opens)
            for (words in listOf("- [ok] The list", "10:05 Nell")) {
                assertNull(desk.lacking(desk.line(words)), "$opens, $words")
                assertEquals(DeskRoad.THERE, desk.to(desk.line(words)), "$opens, $words")
            }
        }
    }

    /** What he was sent on the first evening he still has on the second. */
    @Test
    fun whatHeHadOnTheEveningBeforeHeHasOnThisOne() {
        val desk = desk(FIRST.inc(), opens = "Nell sent a document")
        assertEquals(DeskRoad.THERE, desk.to(desk.line("11:05 Nell")))
        assertNull(desk.lacking(desk.line("11:05 Nell")))
    }

    /** On the second evening he shows what came on the first, and the third knows that he did. */
    @Test
    fun whatHeHadOnTheFirstEveningCountsOnTheThird() {
        val desk = desk(FIRST.inc().inc(), opens = "Nell sent a document")
        assertTrue(FlagId("READ") in desk.frame.step.world.flags)
    }

    /** The second evening begins with what somebody can have done on the first, and nobody can have shown the list there. */
    @Test
    fun anEveningBeginsAsSomebodyCanHaveEndedTheOneBefore() {
        for ((opens, shown) in mapOf("Nell sent a document" to false, "Nell sent a photo" to true)) {
            val flags =
                desk(FIRST.inc(), opens)
                    .frame.step.world.flags
            assertEquals(shown, FlagId("SEEN") in flags, opens)
        }
    }

    /** Whoever writes the second evening is not stopped by a hole in the first, but the desk knows of it. */
    @Test
    fun anEveningBehindOneWithoutAnEndOpensAndSaysSo() {
        val open = book(FIRST.inc(), opens = "Nell sent a document", first = "retry")
        assertEquals(FIRST, open.stuck)
        assertTrue(FlagId("SEEN") in open.run.frame.step.world.flags)
        assertEquals(DeskRoad.THERE, open.run.to(open.run.line("11:05 Nell")))
        assertNull(book(FIRST.inc(), opens = "Nell sent a photo", first = "retry").stuck)
    }

    /** With the flag the list comes before the question. Without it the answer he gave is no answer any more. */
    @Test
    fun aForcedFlagTakesTheAnswerAwayWithTheThing() {
        val desk = desk(FIRST, opens = "Nell sent a drawing")
        assertEquals(DeskRoad.THERE, desk.to(desk.line("10:05 Nell")))
        val road = desk.frame.journal
        assertEquals(false, desk.force(FlagId("ASKED"), true))
        assertEquals(desk.line("? SHOW"), desk.frame.lines.now)
        assertEquals(road.dropLast(1), desk.frame.journal)
    }

    private fun desk(
        episode: Int,
        opens: String,
    ): DeskRun = book(episode, opens).run

    /** The list lies in his files from the line that begins as [opens]. He leaves the [first] question or has to answer it. */
    private fun book(
        episode: Int,
        opens: String,
        first: String = "commit",
    ): DeskBook {
        val folder = home.newFolder().toPath()
        for ((name, text) in texts(opens, first)) folder.write(name, text)
        val outcome = DeskBook.open(folder, episode)
        val faults = outcome.problemsOrEmpty().filter { it.severity == Severity.ERROR }
        return assertNotNull(outcome.getOrNull(), "$faults")
    }

    private fun Path.write(
        name: String,
        text: String,
    ) {
        val file = resolve(name)
        Files.createDirectories(file.parent)
        Files.writeString(file, text.trimIndent() + "\n")
    }

    /** The line of the script that begins so. */
    private fun DeskRun.line(start: String): SourceRef {
        val at = script.indexOfFirst { it.startsWith(start) }
        check(at >= 0) { start }
        return frame.lines.now.copy(line = at.inc())
    }

    private fun texts(
        opens: String,
        first: String,
    ) = mapOf(
        "title.toml" to TITLE,
        "cast.toml" to CAST,
        "files.toml" to FILES.replace("OPENS", opens),
        "seasons/s1/e1.story" to ONE,
        "seasons/s1/e1.bind.toml" to shown("SHOW · What does he show her?", "The list", "Nothing", first) + PAPER,
        "seasons/s1/e2.story" to TWO,
        "seasons/s1/e2.bind.toml" to
            shown("SHOW · What does he show her now?", "The same list", "Nothing at all", "commit"),
        "seasons/s1/e3.story" to THREE,
    )

    private fun shown(
        question: String,
        right: String,
        wrong: String,
        resolve: String,
    ) = """
        [[choice]]
        at = "$question"
        present = "tool"
        tool = "cross"
        resolve = "$resolve"
        [[choice.option]]
        at = "$right"
        targets = ["file(list)"]
        [[choice.option]]
        at = "$wrong"
        targets = ['text("nothing")']
        """.trimIndent() + "\n"

    private companion object {
        const val FIRST = 1
        const val TITLE = """
            id = "hand"
            name = "Hand"
            version = 1
            engineApi = 1
            vocab = { me = "ME", tools = { SHOW = "cross" } }
            seasons = [{ id = "s1", name = "One", episodes = [
              { id = "e1", number = 1, file = "e1.story" }, { id = "e2", number = 2, file = "e2.story" },
              { id = "e3", number = 3, file = "e3.story" } ] }]
            apps = [{ id = "chat", kind = "chat", label = "Chats" }, { id = "files", kind = "files", label = "Files" }]
        """
        const val CAST = """
            [[contacts]]
            id = "ash"
            name = "Ash"
            aliases = ["ME"]
            kind = "ME"
            [[contacts]]
            id = "nell"
            name = "Nell"
            [[threads]]
            id = "nell"
            written = "Nell"
            title = "Nell"
            kind = "CHAT"
            host = "chat"
            members = ["ash", "nell"]
        """
        const val FILES = """
            [[folder]]
            id = "shed"
            name = "Shed"
            [[file]]
            id = "list"
            folder = "shed"
            name = "List"
            kind = "document"
            date = "3 Mar 2031"
            doc = "list-text"
            visibleFrom = { episode = 1, anchor = 'event("OPENS")' }
        """
        const val PAPER = """
[[doc]]
id = "list-text"
template = "typed"
pages = ["Rake, spade, lamp"]
"""
        const val ONE = """
            = EP 1 | One | 3 Mar 2031 | He is asked for a list.
            @ Nell
            * Nell sent a sketch · the shed
            10:00 Nell: You said there is a list.
            ? Reply
            - [ok] Which one? => Nell: "The one from the shed." {ASKED}
            - [ok] Later => Nell: "Now, please."
            % IF -ASKED | She helps him
            * Nell sent a drawing · a lamp
            % END
            * Nell sent a photo · an empty shed
            10:02 ME: Let me look.
            ? SHOW · What does he show her?
            - [ok] The list => Nell: "That is the one." {SEEN}
            - [x] Nothing => Nell: "Come back with it."
            % IF SEEN | She has read it
            10:05 Nell: So the lamp was his.
            % END
            * Nell sent a document · the list
            10:10 Nell: Read that.
            ! 10:20 · Chats · Nell is waiting.
        """
        const val TWO = """
            = EP 2 | Two | 4 Mar 2031 | He is asked again.
            @ Nell
            11:00 Nell: And now?
            ? SHOW · What does he show her now?
            - [ok] The same list => Nell: "Thank you." {READ}
            - [x] Nothing at all => Nell: "Never mind."
            % IF READ | She has read it
            11:05 Nell: The lamp again.
            % END
            11:10 Nell: Good night.
            ! 11:20 · Chats · Nell has gone.
        """
        const val THREE = """
            = EP 3 | Three | 5 Mar 2031 | She tells him.
            @ Nell
            % IF READ | She has read it
            12:00 Nell: It was his lamp.
            % END
            12:10 Nell: That is all.
            ! 12:20 · Chats · Nell is typing.
        """
    }
}
