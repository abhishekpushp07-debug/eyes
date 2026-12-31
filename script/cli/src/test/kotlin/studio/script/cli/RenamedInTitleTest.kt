package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.cli.IntakeEvening.Companion.chapter
import java.nio.file.Path
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.io.path.writeLines
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** She keeps her title in order: a chapter gets a name she can read, and one goes that she does not want any more. */
@Suppress("MagicNumber") // Numbers of chapters.
internal class RenamedInTitleTest {
    @get:Rule val temporary = TemporaryFolder()

    /** Three chapters, moved in once. */
    private fun evening() =
        IntakeEvening(temporary.newFolder().toPath()).apply {
            for (number in 1..CHAPTERS) file("e$number.txt", chapter(number))
            assertEquals(emptyList(), asked())
        }

    private fun IntakeEvening.asked(vararg again: Int): List<String> {
        replace = again.toSet()
        val moved = move()
        return moved.questions.filter { it.ask.stops }.map { "${it.doubt.code} ${it.doubt.ref.file}" }
    }

    private fun Path.change(change: (String) -> String) =
        writeText(
            change(readText()).also {
                assertTrue(it != readText())
            },
        )

    private fun IntakeEvening.call(name: String) {
        season.resolve("e2.txt").moveTo(season.resolve(name))
        place.resolve("title.toml").change { it.replace("e2.txt", name) }
    }

    private val IntakeEvening.sealed get() = season.resolve("SHA256SUMS").readLines().map { it.substringAfter("  ") }

    @Test
    fun aChapterWithTheSameLettersAndANewNameIsTheSameChapter() {
        for (name in listOf("two.txt", "e2.story")) {
            val evening = evening().apply { call(name) }
            assertEquals(emptyList(), evening.asked(), name)
            assertEquals(listOf("e1.txt", "e3.txt", name).sorted(), evening.sealed.sorted())
            assertFalse(evening.season.resolve("e2.txt").exists(), "one chapter lies there once")
        }
    }

    @Test
    fun aNewVersionTakesTheNewNameWithIt() {
        val evening = evening().apply { call("two.txt") }
        val other = chapter(2, "@ Rue\n\n10:00 Rue: Good evening.")
        evening.file("e2.txt", other)
        assertEquals(listOf("STORY_CHAPTER_SEALED two.txt"), evening.asked())
        assertEquals(emptyList(), evening.asked(2))
        assertEquals(other, evening.season.resolve("two.txt").readText())
    }

    /** It was changed there as well, so its letters no longer tell which chapter it is. */
    @Test
    fun aRenamedChapterThatWasChangedIsAskedAboutAndCanBeGivenAnew() {
        val evening = evening().apply { call("two.txt") }
        evening.season.resolve("two.txt").change { it.replace("Hello.", "Hallo.") }
        assertTrue("STORY_CHAPTER_GONE e2.txt" in evening.asked())
        assertEquals(emptyList(), evening.asked(2))
        assertEquals(chapter(2), evening.season.resolve("two.txt").readText())
    }

    @Test
    fun aChapterThatIsGoneComesBackOrGoesForGood() {
        val gone = listOf("STORY_CHAPTER_GONE e3.txt")
        val back = evening()
        back.season.resolve("e3.txt").deleteExisting()
        back.drafts.resolve("e3.txt").moveTo(back.root.resolve("e3.txt"))
        assertEquals(gone, back.asked())
        back.root.resolve("e3.txt").moveTo(back.drafts.resolve("e3.txt"))
        assertEquals(emptyList(), back.asked())
        assertTrue(back.season.resolve("e3.txt").exists())

        val away = evening()
        for (folder in listOf(away.season, away.drafts)) folder.resolve("e3.txt").deleteExisting()
        away.season.resolve("e3.bind.toml").deleteExisting()
        val row = "[[seasons.episodes]]"
        away.place.resolve("title.toml").change {
            it
                .split(row)
                .filterNot { part ->
                    "e3.txt" in part
                }.joinToString(row)
        }
        assertEquals(gone, away.asked())
        val list = away.season.resolve("SHA256SUMS")
        list.writeLines(list.readLines().filterNot { "e3.txt" in it })
        assertEquals(emptyList(), away.asked())
        assertEquals(listOf("e1.txt", "e2.txt"), away.sealed)
    }

    @Test
    fun aChapterThatIsGoneAndComesInAnotherVersionIsOneQuestion() {
        val evening = evening()
        evening.season.resolve("e2.txt").deleteExisting()
        evening.file("e2.txt", chapter(2, "@ Rue\n\n10:00 Rue: Good evening."))
        assertEquals(listOf("STORY_CHAPTER_SEALED e2.txt"), evening.asked())
        assertEquals(emptyList(), evening.asked(2))
    }

    /** She renames a chapter, keeps a copy beside it, and moves in the next evening alone. The copy is hers to throw away. */
    @Test
    fun aCopyBesideARenamedChapterIsNotTakenForIt() {
        val evening = evening().apply { call("two.txt") }
        val copy = evening.season.resolve("two_old.txt")
        copy.writeText(evening.season.resolve("two.txt").readText())
        for (number in 1..CHAPTERS) evening.drafts.resolve("e$number.txt").deleteExisting()
        evening.file("e4.txt", chapter(4))
        assertEquals(emptyList(), evening.asked())
        assertTrue("two.txt" in evening.sealed, "${evening.sealed}")
        copy.deleteExisting()
        assertEquals(emptyList(), evening.asked())
        evening.season.resolve("two.txt").change { it.replace("Hello.", "Hallo.") }
        assertEquals(listOf("STORY_SEAL_BROKEN two.txt"), evening.asked())
    }

    /** Somebody threw the list of sums away. The next evening makes a whole one again, by the names that the title has. */
    @Test
    fun aLostListOfSumsComesBackWithEveryNameThatTheTitleHas() {
        val evening = evening().apply { call("two.txt") }
        evening.season.resolve("SHA256SUMS").deleteExisting()
        assertEquals(emptyList(), evening.asked())
        assertEquals(listOf("e1.txt", "e3.txt", "two.txt"), evening.sealed.sorted())
    }

    /** A name that says another number is no new name for this chapter. */
    @Test
    fun aChapterUnderAnotherNumberIsNamed() {
        val evening = evening()
        evening.season.resolve("e2.txt").moveTo(evening.season.resolve("e4.txt"))
        evening.drafts.resolve("e2.txt").deleteExisting()
        assertTrue("STORY_CHAPTER_GONE e2.txt" in evening.asked())
    }

    private companion object {
        const val CHAPTERS = 3
    }
}
