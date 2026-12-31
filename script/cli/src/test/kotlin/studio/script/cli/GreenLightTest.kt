package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.moveTo
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "It can be played tonight" is the line she goes by. What has to be true before anybody reads it. */
@Suppress("MagicNumber")
class GreenLightTest {
    @get:Rule val temporary = TemporaryFolder()
    private val evening by lazy { IntakeEvening(temporary.newFolder("studio").toPath()) }
    private val reports: Path get() = evening.root.resolve("build/reports/titles/lamp")

    private fun List<String>.isGreen() = any { it.startsWith("It can be played tonight.") || "installDebug" in it }

    /** Who gives the key back is asked for it all the same. */
    private val guess =
        """
        @ Rue

        10:00 Rue: Do you keep the key?
        ? The key
        - [ok] Keep it => Rue: Good. {KEPT}
        - [ok] Give it back => Rue: Fine.
        % IF KEPT | He has it.
        + P01 | The key | Brass.
        % END
        10:05 Rue: What opens the shed?
        ? What opens it
        - [pin P01] The key => Rue: Open.
        - [x] Nothing => Rue: No.
        """.trimIndent()

    private fun answer(say: String) {
        val page = reports.resolve("intake.md").readText()
        val mark = checkNotNull(Regex("line 13\\*\\* · mark `([0-9a-f]+)`").find(page)).groupValues.last()
        val book = evening.place.resolve("book").createDirectories()
        book.resolve("answers.toml").writeText("[[answer]]\nid = \"$mark\"\nsay = \"$say\"\n")
    }

    /** The first answer that docs/questions.md offers. She has not done it yet. */
    @Test
    fun toPromiseThatItWillBeMendedIsNoWayOnForThePlayer() {
        evening.file("e1.txt", IntakeEvening.chapter(1, guess))
        assertEquals(CONTENT_ERROR, evening.type("--play").first)
        answer("I show it to him earlier")
        val (code, said) = evening.type("--play")
        assertEquals(CONTENT_ERROR, code, "$said")
        assertFalse(said.isGreen(), "$said")
        answer("It is MEANT, he shall guess")
        assertTrue(evening.type("--play").second.isGreen())
    }

    /** Not a word about her answers or about a mistake of the studio: there is no room for the packs. */
    @Test
    fun aDiskThatTakesNoPacksIsNoRobotThatStoodStill() {
        evening.file("e1.txt", IntakeEvening.chapter(1))
        assertTrue(evening.type("--play").second.isGreen(), "yesterday there was room")
        val packs = evening.root.resolve("build/titles")
        packs.moveTo(packs.resolveSibling("away"))
        packs.writeText("a file where the folder should be")
        val (code, said) = evening.type("--play")
        assertEquals(CONTENT_ERROR, code)
        assertTrue(said.single().startsWith("The chapters have moved in. The page or the packs"), "$said")
        assertTrue(evening.season.resolve("e1.txt").exists())
        assertFalse(reports.resolve("intake.md").exists(), "a page that promises something would outlive it")
    }

    /** By the time she reads it, all that belongs to it is there. */
    @Test
    fun theFirstLineIsSaidWhenThePageStands() {
        evening.file("e1.txt", IntakeEvening.chapter(1))
        var there: Boolean? = null
        val screen =
            object : PrintStream(ByteArrayOutputStream()) {
                override fun append(text: CharSequence?): PrintStream {
                    if (there == null) there = reports.resolve("intake.json").exists()
                    return super.append(text)
                }
            }
        assertNull(there)
        runCli(arrayOf("story", "intake", "drafts", "--into", "lamp"), evening.root, screen)
        assertEquals(true, there)
    }

    /** What was green yesterday is not green because yesterday's page and packs are still lying there. */
    @Test
    fun yesterdaysGreenLightDoesNotShineOnTodaysEvening() {
        evening.file("e1.txt", IntakeEvening.chapter(1))
        assertTrue(evening.type("--play").second.isGreen())
        evening.file("e2.txt", IntakeEvening.chapter(2, guess.replace("P01", "P02")))
        val (code, said) = evening.type("--play")
        assertEquals(CONTENT_ERROR, code, "$said")
        assertFalse(said.isGreen())
        assertFalse(listOf(reports.resolve("intake.md").readText()).isGreen())
        // It never comes to its second chapter's page: the folder is not clear.
        evening.file("e2.txt", "")
        assertFalse(evening.type("--play").second.isGreen())
        evening.drafts.resolve("e2.txt").deleteExisting()
        assertFalse(
            evening.type("--play").second.isGreen(),
            "the chapter that is in the title is still the one without a way on",
        )
    }
}
