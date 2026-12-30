package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ProblemCode.STORY_CHAPTER_GAP
import studio.kernel.ProblemCode.STORY_CHAPTER_NUMBER
import studio.kernel.ProblemCode.STORY_CHAPTER_TWICE
import studio.kernel.ProblemCode.STORY_CHAPTER_UNNAMED
import studio.script.cli.story.ChapterFile
import studio.script.cli.story.ChapterFiles
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.name
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class ChapterFilesTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun folder(vararg files: Pair<String, String>): Path {
        val root = temporary.newFolder().toPath()
        for ((name, text) in files) {
            val file = root.resolve(name)
            file.parent.createDirectories()
            file.writeText(text)
        }
        return root
    }

    private fun chapter(number: Int) = "= EP $number | Name | 1 Jan 2030 | Somebody waits.\n* 10:00 · A door.\n"

    private fun questions(
        folder: Path,
        known: Set<Int> = emptySet(),
    ) = assertIs<Outcome.Err>(ChapterFiles.find(folder, known)).problems

    private fun codes(vararg files: Pair<String, String>): List<ProblemCode> = questions(folder(*files)).map { it.code }

    @Test
    fun theFirstLineSaysWhichChapterItIsWhateverTheFileIsCalled() {
        val folder =
            folder(
                "Chapter 5.txt" to chapter(5),
                "e04.txt" to "\uFEFF" + chapter(4).replace("\n", "\r\n"),
                "03 - The gate.TXT" to chapter(3),
                "e02/e02.txt" to chapter(2),
                "the first one, final.txt" to "\n" + chapter(1),
                "People.txt" to "Everybody I need\n",
                "e02/contacts.txt" to "Somebody\n",
                ".e6.txt.swp" to "x",
                "2029.md" to "x",
            )
        val found = assertIs<Outcome.Ok<List<ChapterFile>>>(ChapterFiles.find(folder)).value
        assertEquals((1..5).toList(), found.map { it.number })
        assertEquals("the first one, final.txt", found.first().file.name)
        assertEquals("e1.txt", found.first().name)
    }

    @Test
    fun whatIsNotClearIsAskedAndNothingIsHandedOut() {
        val one = "1.txt" to chapter(1)
        assertEquals(listOf(STORY_CHAPTER_TWICE), codes(one, "one more.txt" to chapter(1)))
        assertEquals(listOf(STORY_CHAPTER_GAP, STORY_CHAPTER_GAP), codes(one, "4.txt" to chapter(4)))
        assertEquals(listOf(STORY_CHAPTER_NUMBER), codes(one, "3.txt" to chapter(2), "x.txt" to chapter(3)).take(1))
        assertEquals(listOf(STORY_CHAPTER_UNNAMED), codes(one, "Chapter 2.txt" to "A door. EP 2\n"))
        assertEquals(listOf(STORY_CHAPTER_GAP), codes("People.txt" to "Everybody\n"))
    }

    @Test
    fun aChapterThatTheTitleHasAlreadyIsNoGap() {
        val folder = folder("e3.txt" to chapter(3))
        assertIs<Outcome.Ok<*>>(ChapterFiles.find(folder, setOf(1, 2)))
        assertEquals(listOf(STORY_CHAPTER_GAP), questions(folder, setOf(1)).map { it.code })
    }

    @Test
    fun aQuestionRepeatsNoWordOfAFileNameOrOfAChapter() {
        val asked =
            questions(
                folder(
                    "01 - The killer.txt" to "The killer enters.\n",
                    "02 - The killer.txt" to chapter(7),
                    "The killer.txt" to chapter(7),
                ),
            )
        val named = asked.joinToString { it.ref?.file.orEmpty() }
        assertTrue("called 1" in named && "called 2" in named && "without a number" in named, named)
        assertFalse(asked.any { "killer" in "$it" || "Somebody" in "$it" })
    }
}
