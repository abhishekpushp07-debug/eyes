package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.IntakeEvening.Companion.chapter
import studio.script.cli.story.Doubt
import studio.script.cli.story.NewVersion
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteExisting
import kotlin.io.path.deleteIfExists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The first season is told. She has begun the second one, and its chapters count from one again. */
@Suppress("MagicNumber") // Numbers of chapters.
class SecondSeasonTest {
    @get:Rule val temporary = TemporaryFolder()

    private val evening by lazy {
        IntakeEvening(temporary.newFolder().toPath()).apply {
            for (number in 1..2) file("e$number.txt", chapter(number))
            move()
            for (number in 1..2) drafts.resolve("e$number.txt").deleteExisting()
            place.resolve("title.toml").appendText(
                "\n[[seasons]]\nid = \"s2\"\nname = \"Season 2\"\n\n[[seasons.episodes]]\n" +
                    "id = \"again\"\nnumber = 1\nfile = \"e1.txt\"\nname = \"Name\"\n",
            )
            place
                .resolve("seasons/s2")
                .createDirectories()
                .resolve("e1.txt")
                .writeText(second(1))
        }
    }

    private fun second(number: Int) = chapter(number).replace("Hello.", "Here I am again.")

    private fun IntakeEvening.first() = state().filterKeys { it.startsWith("seasons/s1/") }

    @Test
    fun itsChaptersMoveInAndTheFirstSeasonStaysAsItIs() {
        val before = evening.first()
        evening.file("e2.txt", second(2))
        val (code, said) = evening.type("--play")
        assertEquals(SUCCESS, code, "$said ${evening.root.resolve("build/reports/titles/lamp/intake.md").readText()}")
        assertEquals(before, evening.first())
        assertEquals(second(2), evening.place.resolve("seasons/s2/e2.txt").readText())
        val list =
            evening.place
                .resolve("title.toml")
                .readText()
                .lines()
                .filter { it.startsWith("id = ") }
        assertEquals(list.distinct(), list)
        // A second time there is nothing to do.
        val whole = evening.state()
        assertEquals(SUCCESS, evening.type().first)
        assertEquals(whole, evening.state())
    }

    /** Chapter 1 is the one of the second season. The one of the first has the same number and the same name of a file. */
    @Test
    fun aNewVersionIsOneOfTheLastSeason() {
        val before = evening.first()
        evening.file("e1.txt", second(1).replace("again.", "again, my dear."))
        assertTrue(evening.move().refused, "it is sealed")
        evening.replace = setOf(1)
        assertEquals(emptyList(), evening.move().faults)
        assertEquals(before, evening.first())
        assertTrue("my dear" in evening.place.resolve("seasons/s2/e1.txt").readText())
    }

    /**
     * Both chapters are number 1. What was bound to hers is asked about, and not that of the first season, in whatever order the
     * disk names the two folders.
     */
    @Test
    fun aBindingIsThatOfTheLastSeason() {
        val seasons = evening.place.resolve("seasons")
        for (name in listOf("s2", "s3", "next", "after")) {
            if (name != "s2") seasons.resolve("s2").moveTo(seasons.resolve(name))
            // On some disks the folder that got its name last comes first.
            seasons.resolve("s1").moveTo(seasons.resolve("away")).moveTo(seasons.resolve("s1"))
            assertEquals(listOf(Doubt(NewVersion.SLIPPED, HERS, HERS)), slippedIn(name), name)
            if (name != "s2") seasons.resolve(name).moveTo(seasons.resolve("s2"))
        }
    }

    private fun slippedIn(name: String): List<Doubt> {
        val season = evening.place.resolve("seasons/$name")
        val list = evening.place.resolve("title.toml")
        val before = list.readText()
        list.writeText(before.replace("id = \"s2\"", "id = \"$name\""))

        fun asks(words: String) =
            second(1).replace("again.", "again.\n? $words\n- [ok] Yes => It creaks.\n- [ok] No => Locked.")
        season.resolve("SHA256SUMS").deleteIfExists()
        season.resolve("e1.txt").writeText(asks("Which door is open"))
        season.resolve("e1.bind.toml").writeText(
            "[[choice]]\nat = \"Which\"\ndeadline = 10\n[[choice.option]]\nat = \"No\"\nonTimeout = true\n",
        )
        evening.drafts.resolve("e1.txt").deleteIfExists()
        evening.replace = emptySet()
        assertEquals(emptyList(), evening.move().faults)
        evening.replace = setOf(1)
        evening.file("e1.txt", asks("Which of them lied to you about the money"))
        val moved = evening.move()
        assertEquals(emptyList(), moved.faults)
        list.writeText(before)
        return moved.questions.map { it.doubt }.filter { it.code == NewVersion.SLIPPED }
    }

    private companion object {
        val HERS = SourceRef("e1.txt", 6)
    }
}
