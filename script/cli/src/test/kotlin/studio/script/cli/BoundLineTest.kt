package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.story.Doubt
import studio.script.cli.story.Found
import studio.script.cli.story.MovePage
import studio.script.cli.story.Moved
import studio.script.cli.story.NewVersion
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What was bound to a line stays with that line, or somebody is asked. It never goes over to another one in silence. */
@Suppress("MagicNumber")
class BoundLineTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { IntakeEvening(temporary.newFolder("studio").toPath()) }

    private fun talk(vararg lines: String) = "@ Rue\n\n${lines.joinToString("\n")}"

    private fun moveIn(vararg lines: String): Moved {
        evening.file("e1.txt", IntakeEvening.chapter(1, talk(*lines)))
        return evening.move()
    }

    private fun bound(
        binding: String,
        vararg lines: String,
    ) {
        assertEquals(emptyList(), moveIn(*lines).faults)
        evening.season.resolve("e1.bind.toml").appendText(binding)
        val moved = evening.move()
        assertFalse(moved.refused, "${moved.faults} ${moved.questions.map { it.doubt }}")
        evening.replace = setOf(1)
    }

    private val Moved.asked get() = questions.map { it.doubt }.filter { it.code.startsWith("STORY_BINDING") }

    private fun slipped(
        now: Int,
        was: Int,
    ) = listOf(Doubt(NewVersion.SLIPPED, SourceRef("e1.txt", now), SourceRef("e1.txt", was)))

    private fun ask(
        prompt: String,
        first: String = "Yes",
    ) = "? $prompt\n- [ok] $first => It creaks.\n- [ok] No => Locked."

    private fun clock(
        at: String,
        more: String = "",
    ) = "\n[[choice]]\nat = \"$at\"\n${more}deadline = 10\n[[choice.option]]\nat = \"No\"\nonTimeout = true\n"

    /** `nth = 2` is the second of three now, and that is another question than it was. */
    @Test
    fun theSecondOfTwoAlikeIsNotTheSecondOfThree() {
        val two = arrayOf(ask("Your answer"), "10:05 Rue: And the shed?", ask("Your answer"))
        bound(clock("Your answer", "nth = 2\n"), *two)
        val moved = moveIn(ask("Your answer"), "10:03 Rue: And the cellar?", *two)
        assertEquals(slipped(now = 9, was = 9), moved.asked)
    }

    /** Of three questions alike the second one is taken out, so the third one is the second. */
    @Test
    fun whoComesAfterTheOneThatIsGoneDoesNotInheritItsBinding() {
        val last = arrayOf("10:07 Rue: And the attic?", ask("Your answer"))
        val first = ask("Your answer")
        bound(clock("Your answer", "nth = 2\n"), first, "10:05 Rue: And the shed?", ask("Your answer"), *last)
        assertEquals(slipped(now = 9, was = 9), moveIn(first, *last).asked)
    }

    /** The word stands in a message as well, and that one stayed. */
    @Test
    fun aMessageWithTheSameWordIsNoWitnessForAQuestion() {
        val hello = "10:00 Rue: Which way did you come?"
        bound(clock("Which"), hello, ask("Which door is open"))
        assertEquals(slipped(6, 6), moveIn(hello, ask("Which of them lied to you about the money")).asked)
    }

    /** A file in the archive that opens at a line of the chapter hangs on it as much as its bindings do. */
    @Test
    fun aFileThatHangsOnAnotherMessageNowIsAskedAbout() {
        val key = "10:02 Rue: The key hangs behind the clock."
        moveIn("10:00 Rue: Hello.", key)
        evening.season.resolve("e1.bind.toml").appendText(
            "\n[[doc]]\nid = \"list\"\ntemplate = \"typed\"\npages = [\"One.\"]\n",
        )
        evening.place.resolve("files.toml").writeText(
            "[[folder]]\nid = \"desk\"\nname = \"Desk\"\n\n" +
                "[[file]]\nid = \"list\"\nfolder = \"desk\"\nname = \"The list\"\n" +
                "visibleFrom = { episode = 1, anchor = 'message(rue, \"The key\")' }\n" +
                "kind = \"document\"\ndate = \"3 Mar 2031\"\ndoc = \"list\"\n",
        )
        assertEquals(emptyList(), evening.move().faults)
        evening.replace = setOf(1)
        assertEquals(emptyList(), moveIn("10:00 Rue: Hello.", "10:01 Rue: Listen.", key).asked, "it only moved")
        val moved = moveIn("10:00 Rue: Hello.", "10:02 Rue: The keyboard player sends you his love.")
        assertFalse(moved.refused)
        assertEquals(slipped(6, 7), moved.asked)
    }

    /** The question moved down and got other words. She is shown where it stands now, not the place where it stood. */
    @Test
    fun aLineThatMovedAndChangedIsShownWhereItStandsNow() {
        bound(clock("Which door is open"), ask("Which door is open"))
        val before = evening.state()
        val moved = moveIn("10:00 Rue: Listen.", "10:01 Rue: Somebody is there.", "", ask("Which door stands ajar"))
        assertTrue(moved.refused)
        assertEquals(emptyList(), moved.faults)
        assertEquals(listOf(Doubt(NewVersion.LOST, SourceRef("e1.txt", 8), SourceRef("e1.txt", 5))), moved.asked)
        assertEquals(before, evening.state())
    }

    /** Only Windows wrote its line ends: no line is new, everything stays bound, and the bytes are hers. */
    @Test
    fun windowsLineEndsAreNoNewLines() {
        bound(clock("Which"), ask("Which door is open"))
        val text = IntakeEvening.chapter(1, talk(ask("Which door is open"))).replace("\n", "\r\n")
        evening.file("e1.txt", text)
        val moved = evening.move()
        assertFalse(moved.refused, "${moved.faults} ${moved.questions.map { it.doubt }}")
        assertEquals(emptyList(), moved.asked)
        val version = moved.found.versions.getValue(1)
        assertEquals(0 to 0, version.gone.size to version.fresh.size)
        assertEquals(text, evening.season.resolve("e1.txt").readText())
    }

    /** She has put the second evening before the first one, and says that both are new. */
    @Test
    fun twoChaptersThatChangedPlacesAskForEachBindingAndTakeNothing() {
        evening.file("e2.txt", IntakeEvening.chapter(2, talk(ask("Whose boat is it"))))
        moveIn(ask("Which door is open"))
        evening.season.resolve("e1.bind.toml").appendText(clock("Which door"))
        evening.season.resolve("e2.bind.toml").appendText(clock("Whose boat"))
        assertFalse(evening.move().refused)
        val before = evening.state()
        evening.file("e2.txt", IntakeEvening.chapter(2, talk(ask("Which door is open"))))
        val sealed = moveIn(ask("Whose boat is it"))
        assertTrue(sealed.refused, "both are sealed")
        assertEquals(emptySet(), sealed.found.versions.keys, "she has not said that one is written anew")
        evening.replace = setOf(1, 2)
        val moved = evening.move()
        assertEquals(emptyList(), moved.faults)
        val lost = listOf("e1.txt", "e2.txt").map { Doubt(NewVersion.LOST, SourceRef(it, 5), SourceRef(it, 5)) }
        assertEquals(lost, moved.asked)
        assertEquals(before, evening.state())
    }

    /** Both chapters come anew, and a word of the second one's binding was in both. The question names the chapter it belongs to. */
    @Test
    fun aBindingNamesItsOwnChapterFirst() {
        evening.file("e2.txt", IntakeEvening.chapter(2, talk(ask("Which door is open"))))
        moveIn("10:00 Rue: Which door is open, I ask you?")
        evening.season.resolve("e2.bind.toml").appendText(clock("Which door is open"))
        assertFalse(evening.move().refused)
        evening.replace = setOf(1, 2)
        evening.file("e2.txt", IntakeEvening.chapter(2, talk(ask("Which gate is open"))))
        val moved = moveIn("10:00 Rue: Which gate is open, I ask you?")
        assertEquals(listOf(Doubt(NewVersion.LOST, SourceRef("e2.txt", 5), SourceRef("e2.txt", 5))), moved.asked)
    }

    /** In the title it bears a name of her own, and that may be a word of the story. */
    @Test
    fun aChapterWithANameOfItsOwnIsShownByItsNumber() {
        bound(clock("Which"), ask("Which door is open"))
        evening.season.resolve("e1.txt").moveTo(evening.season.resolve("plover.txt"))
        val list = evening.place.resolve("title.toml")
        list.writeText(list.readText().replace("e1.txt", "plover.txt"))
        val moved = moveIn(ask("Which of them lied to you about the money"))
        assertFalse(moved.refused)
        val page = MovePage(moved)
        assertFalse("plover" in page.text() + page.json(), "a name can give the story away")
        assertContains(page.text(), "- chapter 1: 1 lines are new, 1 are gone.")
        assertContains(page.text(), "**chapter 1, line 5**, see also chapter 1, line 5")
        val also = "\"also\": {\n                \"file\": \"chapter 1\",\n                \"line\": 5"
        assertContains(page.json(), also)
        // The file of the third chapter is called like nothing in particular, and that of the second like the fourth.
        val found = Found(called = mapOf("plover.txt" to 3, "e4.txt" to 2))
        val faults =
            listOf("plover.txt" to 5, "e4.txt" to 7).map { (file, line) ->
                Doubt("PARSE_TOML", SourceRef(file, line))
            }
        assertContains(MovePage(Moved(refused = true, emptyList(), faults, found)).text(), "| 2 | 3: 5; 2: 7 |")
    }

    @Test
    fun aVersionThatIsTheSameLeavesEveryByteAsItIs() {
        bound(clock("Which"), ask("Which door is open"))
        val before = evening.state()
        assertEquals(emptyList(), evening.move().asked)
        assertEquals(before, evening.state())
        evening.place.resolve("book").createDirectories()
        assertFalse(evening.move().refused)
        assertTrue(
            evening.place
                .resolve("book")
                .toFile()
                .isDirectory,
            "an empty folder is hers too",
        )
    }
}
