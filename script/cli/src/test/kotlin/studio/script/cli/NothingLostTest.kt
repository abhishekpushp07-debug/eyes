package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import studio.kernel.SourceRef
import studio.script.cli.IntakeEvening.Companion.chapter
import studio.script.cli.story.Disk
import studio.script.cli.story.Doubt
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.Moved
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the writer has given or typed is there afterwards, and every chapter that came is the one that is played. */
@Suppress("MagicNumber")
class NothingLostTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { IntakeEvening(temporary.newFolder().toPath()) }

    private fun Moved.asked() = questions.map { it.doubt }.filterNot { it.code == "STORY_TITLE_OPEN" }

    private fun doubt(
        code: String,
        file: String,
        line: Int = 1,
    ) = Doubt(code, SourceRef(file, line))

    @Test
    fun aTitleWhoseListIsGoneIsAskedForAndNothingIsWrittenOver() =
        with(evening) {
            file("e1.txt", chapter(1))
            move()
            place.resolve("cast.toml").writeText("# typed by hand\n")
            place.resolve("title.toml").deleteExisting()
            val before = state()
            assertEquals(listOf(doubt("STORY_TITLE_GONE", "title.toml")), move().asked())
            assertEquals(before, state())
            // A binding alone was typed by somebody too.
            season.resolve("e1.txt").deleteExisting()
            season.resolve("SHA256SUMS").deleteExisting()
            assertTrue(move().refused)
        }

    @Test
    fun aCastThatWasThereBeforeTheTitleStaysAsItIs() =
        with(evening) {
            file("e1.txt", chapter(1))
            val cast =
                "[[contacts]]\nid = \"me\"\nname = \"ME\"\nkind = \"ME\"\naliases = [\"ME\"]\n" +
                    "[[contacts]]\nid = \"rue\"\nname = \"Rue\" # my aunt\nkind = \"PERSON\"\n"
            place.createDirectories().resolve("cast.toml").writeText(cast)
            assertFalse(move().refused)
            val now = place.resolve("cast.toml").readText()
            assertTrue(now.startsWith(cast), "only what it lacks comes behind it: her conversation")
            assertEquals(1, Regex("id = \"rue\"\nname").findAll(now).count())
        }

    /** She has begun with herself and leaves the others to the studio, as with every later chapter. */
    @Test
    fun aCastThatWasOnlyBegunIsFilledUp() =
        with(evening) {
            file("e1.txt", chapter(1))
            val cast = "[[contacts]]\nid = \"me\"\nname = \"ME\" # that is me\nkind = \"ME\"\naliases = [\"ME\"]\n"
            place.createDirectories().resolve("cast.toml").writeText(cast)
            val moved = move()
            assertFalse(moved.refused, "${moved.faults} ${moved.questions.map { it.doubt }}")
            val now = place.resolve("cast.toml").readText()
            assertTrue(now.startsWith(cast))
            assertContains(now, "name = \"Rue\"")
            move()
            assertEquals(now, place.resolve("cast.toml").readText())
        }

    @Test
    fun aBindingTypedBeforeItsChapterCameStays() =
        with(evening) {
            file("e1.txt", chapter(1))
            move()
            val typed = "# the door creaks here\n"
            season.resolve("e2.bind.toml").writeText(typed)
            file("e2.txt", chapter(2))
            assertFalse(move().refused)
            assertEquals(typed, season.resolve("e2.bind.toml").readText())
        }

    /** She saved it with an old program. That is a line to mend, and no reason to look at the disk. */
    @Test
    fun aBindingInAnotherCodingIsNamedByItsFile() =
        with(evening) {
            file("e1.txt", chapter(1))
            move()
            val typed = "# The caf\u00e9\n".toByteArray(Charsets.ISO_8859_1)
            season.resolve("e1.bind.toml").writeBytes(typed)
            for (again in listOf(emptySet(), setOf(1))) {
                replace = again
                val moved = move()
                assertTrue(moved.refused)
                assertEquals(listOf("e1.bind.toml"), moved.faults.map { it.ref.file.substringAfterLast('/') })
                assertTrue(typed.contentEquals(season.resolve("e1.bind.toml").readBytes()))
            }
        }

    /** There is no room for her chapter. Nothing in it is wrong, so she is not sent to a line of it. */
    @Test
    fun aFullDiskIsNoFaultOfHerStory() =
        with(evening) {
            file("e1.txt", chapter(1))
            move()
            val before = state()
            file("e2.txt", chapter(2))
            val full =
                object : Disk() {
                    override fun write(
                        file: Path,
                        bytes: ByteArray,
                    ) = throw IOException("No space left on device")
                }
            assertFailsWith<IOException> { MoveIn(Move(drafts, place), full).run() }
            assertEquals(before, state())
        }

    @Test
    fun aFolderWithOnlyTheNewChapterIsEnough() =
        with(evening) {
            file("e1.txt", chapter(1))
            move()
            drafts.resolve("e1.txt").deleteExisting()
            file("e2.txt", chapter(2))
            assertFalse(move().refused)
            assertEquals(listOf(true, true), listOf("e1.txt", "e2.txt").map { season.resolve(it).exists() })
        }

    @Test
    fun aChapterThatTheTitleHasUnderAnotherNameIsTheSameChapter() =
        with(evening) {
            for ((name, row) in listOf("e1.story" to "e1.story", "opening.txt" to "opening.txt")) {
                place.toFile().deleteRecursively()
                file("e1.txt", chapter(1))
                move()
                val list = place.resolve("title.toml")
                list.writeText(list.readText().replace("\"e1.txt\"", "\"$row\""))
                season.resolve("e1.txt").moveTo(season.resolve(name))
                season.resolve("SHA256SUMS").deleteExisting()
                assertFalse(move().refused, name)
                assertFalse(season.resolve("e1.txt").exists(), name)

                file("e1.txt", chapter(1).replace("Hello.", "Good evening."))
                val before = state()
                assertEquals(listOf(doubt("STORY_CHAPTER_SEALED", name)), move().asked())
                assertEquals(before, state())
                replace = setOf(1)
                assertFalse(move().refused, name)
                assertContains(season.resolve(name).readText(), "Good evening.", message = name)
                assertFalse(season.resolve("e1.txt").exists(), name)
                replace = emptySet()
                assertFalse(move().refused, "the seal of $name holds")
            }
        }

    @Test
    fun twoFilesOfOneChapterInTheTitleAreAQuestion() =
        with(evening) {
            file("e1.txt", chapter(1))
            move()
            season.resolve("SHA256SUMS").deleteExisting()
            season.resolve("e1.story").writeText(chapter(1).replace("Hello.", "Good evening."))
            val before = state()
            assertEquals(
                listOf(Doubt("STORY_CHAPTER_TWICE", SourceRef("e1.story", 1), SourceRef("e1.txt", 1))),
                move().asked(),
            )
            assertEquals(before, state())
        }

    @Test
    fun herOwnListOfSumsDecidesWhichLettersComeIn() =
        with(evening) {
            fun sum(text: String) = Hash.sha256(text.encodeToByteArray()).hex
            file("Chapter 1.txt", chapter(1))
            file("e02/e02.txt", chapter(2))
            file("People.txt", "Everybody\n")
            // As Windows writes it, with a star and in capitals, and with a file that is no chapter.
            val list =
                "${sum(
                    chapter(1),
                ).uppercase()} *Chapter 1.txt\r\n${sum(chapter(2))}  ./e02/e02.txt\r\n${sum("old")}  People.txt\r\n"
            file("SHA256SUMS", list)
            assertFalse(move().refused)
            file("SHA256SUMS", "\uFEFF$list")
            assertFalse(move().refused, "Notepad puts a mark in front that nobody sees")
            val before = state()

            file("e02/e02.txt", chapter(2).replace("Hello.", "Hallo."))
            replace = setOf(2)
            assertEquals(listOf(doubt("STORY_CHAPTER_SUM", "e2.txt")), move().asked())
            file("e02/e02.txt", chapter(2))
            file("e3.txt", chapter(3))
            assertEquals(listOf(doubt("STORY_CHAPTER_SUM", "e3.txt")), move().asked(), "nobody has a sum for it")
            drafts.resolve("e3.txt").deleteExisting()
            file("SHA256SUMS", "$list${sum("gone")}  The last one.txt\nwhat is this\n")
            val rows = listOf(4, 5).map { doubt("STORY_CHAPTER_SUM", "SHA256SUMS", it) }
            assertEquals(rows, move().asked(), "a chapter that is not there and a row nobody can read")
            assertEquals(before, state())
        }

    @Test
    fun aNewNameInTheFirstLineIsAskedAboutBecauseThePlayerReadsTheOther() =
        with(evening) {
            file("e1.txt", chapter(1))
            move()
            file("e1.txt", chapter(1).replace("| Name |", "| Another name |"))
            replace = setOf(1)
            val moved = move()
            assertFalse(moved.refused)
            assertEquals(listOf(doubt("STORY_CHAPTER_RENAMED", "e1.txt")), moved.asked())
            val list = place.resolve("title.toml")
            assertContains(list.readText(), "name = \"Name\"")
            list.writeText(list.readText().replace("name = \"Name\"", "name = \"Another name\""))
            assertEquals(emptyList(), move().asked())
        }

    @Test
    fun thePageSaysWhichChaptersWereReadAndHowMuchWasLeftAside() =
        with(evening) {
            file("e1.txt", chapter(1))
            file("e02/e02.txt", chapter(2))
            assertContains(type().second, "Read from the folder: chapters 1, 2.")
            file("e02/plover.md", "x")
            file("The plover.pdf", "x")
            file("old/e1.txt", chapter(1))
            file("RULES.md", "Places: Shed\n")
            file(".e1.txt.swp", "x")
            val (code, said) = type()
            assertEquals(SUCCESS, code, "$said")
            val line =
                "Read from the folder: chapters 1, 2. Left aside and not played: 2 files and 1 folder."
            assertContains(said, line)
            val page = root.resolve("build/reports/titles/lamp/intake.md").readText()
            assertContains(page.lines(), line)
            assertFalse("plover" in page + said)
        }

    /** She says that the second chapter is new, and it lies in another folder or is saved as a document. */
    @Test
    fun aChapterToReplaceThatIsNotInTheFolderIsAskedFor() =
        with(evening) {
            for (number in 1..3) file("e$number.txt", chapter(number))
            move()
            val before = state()
            drafts.resolve("e2.txt").deleteExisting()
            replace = setOf(2)
            assertEquals(listOf(doubt("STORY_CHAPTER_GAP", "the folder")), move().asked())
            file("Chapter 2.docx", "x")
            assertEquals(listOf(doubt("STORY_CHAPTER_UNNAMED", "the file called 2")), move().asked())
            drafts.resolve("Chapter 2.docx").deleteExisting()
            drafts.resolve("e3.txt").deleteExisting()
            replace = setOf(3)
            assertTrue(move().refused, "the last one")
            assertEquals(before, state())
        }
}
