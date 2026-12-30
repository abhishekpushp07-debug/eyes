package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.story.Doubt
import studio.script.cli.story.Moved
import studio.script.cli.story.NewVersion
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A new version of a chapter, and what hangs on its lines from elsewhere or without a word. */
@Suppress("MagicNumber")
class NewVersionElsewhereTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { IntakeEvening(temporary.newFolder("studio").toPath()) }

    private fun talk(vararg lines: String) = "@ Rue\n\n${lines.joinToString("\n")}"

    private val question = "? Which door is open\n- [ok] The green one => It creaks.\n- [ok] The grey one => Locked."
    private val key = "10:02 Rue: The key hangs behind the clock."

    private fun moveIn(
        number: Int,
        vararg lines: String,
    ): Moved {
        evening.file("e$number.txt", IntakeEvening.chapter(number, talk(*lines)))
        return evening.move()
    }

    /** The first chapter is in, with [binding] at its side. */
    private fun bound(
        binding: String,
        vararg lines: String,
    ) {
        assertEquals(emptyList(), moveIn(1, *lines).faults)
        evening.season.resolve("e1.bind.toml").appendText(binding)
        assertEquals(false, evening.move().refused)
        evening.replace = setOf(1)
    }

    /** `[[doc]]` and `[[file]]`, a paper that opens at the line that begins with "The key hangs". */
    private fun paper(episode: Int) {
        evening.season
            .resolve(
                "e1.bind.toml",
            ).appendText("\n[[doc]]\nid = \"list\"\ntemplate = \"typed\"\npages = [\"One.\"]\n")
        val opens = "{ episode = $episode, anchor = 'message(rue, \"The key hangs\")' }"
        evening.place.resolve("files.toml").writeText(
            "[[folder]]\nid = \"desk\"\nname = \"Desk\"\n\n" +
                "[[file]]\nid = \"list\"\nfolder = \"desk\"\nname = \"The list\"\n" +
                "visibleFrom = $opens\nkind = \"document\"\ndate = \"3 Mar 2031\"\ndoc = \"list\"\n",
        )
        assertEquals(emptyList(), evening.move().faults)
    }

    /** A new title has open questions of its own; these are the ones about what is bound. */
    private val Moved.asked get() = questions.map { it.doubt }.filter { it.code.startsWith("STORY_BINDING") }

    @Test
    fun aFileThatOpensAtALineThatIsGoneIsOneQuestionWithBothPlaces() {
        moveIn(1, "10:00 Rue: Hello.", key)
        paper(1)
        evening.replace = setOf(1)
        val moved = moveIn(1, "10:00 Rue: Hello.", "10:02 Rue: A key hangs behind the clock.")
        assertTrue(moved.refused)
        assertEquals(emptyList(), moved.faults)
        assertEquals(listOf(Doubt(NewVersion.LOST, SourceRef("e1.txt", 6), SourceRef("e1.txt", 6))), moved.asked)
    }

    /** Both chapters come anew. The first one lost a line in which a word of the file stands by chance. */
    @Test
    fun ofTwoNewChaptersTheOneIsNamedThatTheFileHangsOn() {
        moveIn(1, "10:00 Rue: Hello.", "10:01 Rue: This document is old.")
        moveIn(2, "10:00 Rue: Hello.", key)
        paper(2)
        evening.replace = setOf(1, 2)
        evening.file("e1.txt", IntakeEvening.chapter(1, talk("10:00 Rue: Hello.")))
        val moved = moveIn(2, "10:00 Rue: Hello.", "10:02 Rue: A key hangs behind the clock.")
        assertEquals(emptyList(), moved.faults)
        assertEquals(listOf(Doubt(NewVersion.LOST, SourceRef("e2.txt", 6), SourceRef("e2.txt", 6))), moved.asked)
    }

    @Test
    fun blanksAtTheEndOfALineAreNoNewLine() {
        val old = listOf("a one", "Rue: See you.", "")
        val version = NewVersion("e1.txt", old, listOf("a one ", "Rue: See you.\t", "  "))
        assertEquals(emptyList<Int>() to emptyList(), version.gone to version.fresh)
        val back = NewVersion("e1.txt", listOf("a one ", "Rue: See you.\t", "  "), old)
        assertEquals(emptyList<Int>() to emptyList(), back.gone to back.fresh)
        assertEquals(listOf(1), NewVersion("e1.txt", old, listOf(" a one") + old.drop(1)).gone)
    }

    private val clock =
        "\n[[choice]]\nat = \"Which\"\ndeadline = 10\n[[choice.option]]\nat = \"The grey\"\nonTimeout = true\n"

    /** Ten seconds for a door are not ten seconds for a confession. Nothing is at fault, so it only asks. */
    @Test
    fun anotherQuestionThatBeginsWithTheSameWordIsNotTakenForTheOldOneInSilence() {
        bound(clock, question)
        val moved = moveIn(1, question.replace("Which door is open", "Which of them lied to you about the money"))
        assertEquals(false, moved.refused)
        assertEquals(listOf(Doubt(NewVersion.SLIPPED, SourceRef("e1.txt", 5), SourceRef("e1.txt", 5))), moved.asked)
        val page = evening.type("--replace", "e1", "--dry").second.joinToString("\n")
        assertContains(evening.season.resolve("e1.txt").readText(), "lied to you")
        assertTrue("Which of them" !in page, "a page never quotes a chapter: $page")
    }

    @Test
    fun aQuestionThatOnlyChangedAWordOrMovedIsNotAskedAbout() {
        bound(clock, question)
        assertEquals(emptyList(), moveIn(1, question.replace("is open", "is ajar")).asked)
        assertEquals(emptyList(), moveIn(1, "10:00 Rue: Listen.", question.replace("is open", "is ajar")).asked)
        val answer = question.replace("is open", "is ajar").replace("=> Locked.", "=> Nobody has had a key for years.")
        assertEquals(emptyList(), moveIn(1, answer).asked)
    }

    @Test
    fun aProofThatStandsOnAnotherMessageNowIsAskedAbout() {
        val old = listOf("a one", "10:05 Rue: See you at eight by the gate.", "b two")
        val new = listOf("a one", "10:05 Rue: See you at court, and bring a lawyer.", "b two")
        val proof = "targets = ['message(rue, \"See you at\")']"

        fun slipped(vararg rows: String) = NewVersion("e1.txt", old, new).slipped(rows.toList())
        val told = Doubt(NewVersion.SLIPPED, SourceRef("e1.txt", 2), SourceRef("e1.txt", 2))
        assertEquals(listOf(told), slipped("[[choice.option]]", "at = \"Eight\"", proof))
        // A word that names no line may stand in both by chance.
        assertEquals(emptyList(), slipped("[[choice]]", "tool = \"at\"", "# at = \"See you\""))
        // Who still finds the old line as well keeps it.
        assertEquals(emptyList(), NewVersion("e1.txt", old, old + new[1]).slipped(listOf(proof)))
        assertNull(NewVersion("e1.txt", old, old).slipped(listOf(proof)).firstOrNull())
    }
}
