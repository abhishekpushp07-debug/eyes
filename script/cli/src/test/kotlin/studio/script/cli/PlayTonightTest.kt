package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.story.Doubt
import studio.script.cli.story.Fits
import studio.script.cli.story.MovePage
import studio.script.cli.story.Moved
import studio.script.cli.story.PlayTonight
import studio.script.cli.story.Questions
import studio.sim.SimSummary
import studio.sim.SimulationFailures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** From the folder with the chapters to the line that puts them on a phone, and never a promise that does not hold. */
@Suppress("MagicNumber")
class PlayTonightTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root: Path by lazy { temporary.newFolder("root").toPath() }

    private fun chapter(body: String) =
        root.resolve("drafts").createDirectories().resolve("e1.txt").writeText(
            "= EP 1 | Name | 3 Mar 2031 | What happens\n\n@ Rue\n\n$body\n\n! The end\n",
        )

    private fun intake(vararg words: String): Pair<Int?, List<String>> {
        root.resolve("titles").createDirectories()
        val out = ByteArrayOutputStream()
        val code = runCli(arrayOf("story", "intake", "drafts", "--into", "lamp", *words), root, PrintStream(out))
        return code to out.toString(Charsets.UTF_8).lines().filter(String::isNotEmpty)
    }

    @Test
    fun theLastLineIsTheOneThatInstallsIt() {
        chapter("10:00 Rue: Are you there?\n10:01 Rue: [photo] The back door.\n10:02 ME: Yes.")
        val (code, said) = intake("--play")
        assertEquals(SUCCESS, code, "$said")
        assertTrue(said.first().startsWith("It can be played tonight."), said.first())
        assertEquals(
            "To play it, connect the phone and type: ./gradlew :app:installDebug -Pstudio.solo=lamp",
            said.last(),
        )
        // What the app is built from lies where the build looks for it, picture or no picture.
        assertTrue(root.resolve("build/titles/lamp/title.pack").exists())
        assertTrue(root.resolve("build/titles/lamp/s1/e01.pack").exists())
        assertFalse(said.any { "back door" in it })
    }

    @Test
    fun aTitleThatDoesNotOpenIsNoTitleForTonight() {
        chapter("10:00 Rue: Are you there?\n10:02 ME: Yes.")
        intake()
        assertTrue(PlayTonight(root, "lamp").reachesTheEnd())
        assertFalse(PlayTonight(root, "lantern").reachesTheEnd())
        root.resolve("titles/lamp/title.toml").writeText("nothing")
        assertFalse(PlayTonight(root, "lamp").reachesTheEnd())
    }

    @Test
    fun nobodyInstallsWhatWasOnlyATryOrDidNotMoveIn() {
        chapter("10:00 Rue: Are you there?\n10:02 ME: Yes.")
        assertEquals(USAGE, intake("--dry-run", "--play").first)
        assertFalse("installDebug" in "${intake("--dry-run")}")
        chapter("10:00 Rue: Are you there?\n? Well\n- [ok")
        val (code, said) = intake("--play")
        assertEquals(CONTENT_ERROR, code)
        assertFalse(said.any { "installDebug" in it }, "$said")
        assertTrue(
            root.resolve("build/reports/titles/lamp/intake.md").readText().startsWith("It cannot be played tonight."),
        )
    }

    /** Who gives the key back is asked for it all the same. */
    private val dead =
        """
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

    @Test
    fun aRoadThatTheCompilerKnowsToBeDeadTakesThePromiseAway() {
        chapter(dead)
        val (code, said) = intake("--play")
        assertEquals(CONTENT_ERROR, code, "$said")
        val reports = root.resolve("build/reports/titles/lamp")
        val (page, json) = listOf("intake.md", "intake.json").map { reports.resolve(it).readText() }
        for (text in said + page.lines().first()) assertFalse("tonight" in text || "installDebug" in text, text)
        assertTrue("\"playable\": false" in json, json)
        assertTrue("**e1.txt, line 13**" in page, page)
        assertTrue(
            said.first().startsWith("It has moved in, but on some road the player cannot answer a question"),
            said.first(),
        )

        // She has said that it is meant, so it is no longer in the way.
        val book = root.resolve("titles/lamp/book").createDirectories()
        book.resolve("answers.toml").writeText("[[answer]]\nid = \"${markOfLine13()}\"\nsay = \"it is meant\"\n")
        val (again, now) = intake("--play")
        assertEquals(SUCCESS, again, "$now")
        assertTrue(now.first().startsWith("It can be played tonight."), now.first())
    }

    /** She has said that the dead road is meant, and nobody leaves this question without the key: only the robot finds that out. */
    @Test
    fun aRoadOnWhichTheRobotStandsStillTakesThePromiseAway() {
        chapter(dead.replace("- [x] Nothing", "- [pin P01 x] Nothing"))
        intake()
        root
            .resolve("titles/lamp/seasons/s1/e1.bind.toml")
            .appendText("\n[[choice]]\nat = \"What opens it\"\nresolve = \"retry\"\n")
        val reports = root.resolve("build/reports/titles/lamp")
        val book = root.resolve("titles/lamp/book").createDirectories()
        book.resolve("answers.toml").writeText("[[answer]]\nid = \"${markOfLine13()}\"\nsay = \"it is meant\"\n")
        val (code, said) = intake("--play")
        assertEquals(CONTENT_ERROR, code, "$said")
        assertTrue(said.first().startsWith("It has moved in, but a robot"), said.first())
        val (page, json) = listOf("intake.md", "intake.json").map { reports.resolve(it).readText() }
        for (text in said + page.lines().first()) assertFalse("tonight" in text || "installDebug" in text, text)
        assertTrue("\"playable\": false" in json, json)
    }

    private fun markOfLine13(): String {
        val page = root.resolve("build/reports/titles/lamp/intake.md").readText()
        return checkNotNull(Regex("line 13\\*\\* · mark `([0-9a-f]+)`").find(page)).groupValues.last()
    }

    @Test
    fun aTryPromisesNothingAboutPlaying() {
        chapter("10:00 Rue: Are you there?\n10:02 ME: Yes.")
        val (code, said) = intake("--dry-run")
        assertEquals(SUCCESS, code)
        assertTrue("playing it to its end was not tried" in said.first(), said.first())
        assertFalse("tonight" in "$said", "$said")
        assertTrue("\"playable\": null" in MovePage(fits(), dry = true).json(), "a program is promised nothing either")
        chapter(dead)
        val (stuck, words) = intake("--dry-run")
        assertEquals(CONTENT_ERROR, stuck)
        assertTrue(words.first().startsWith("On some road the player cannot answer a question"), words.first())
        assertFalse(root.resolve("titles/lamp").exists())
    }

    private fun fits(vararg noticed: Doubt): Moved {
        val intake = Intake(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        return Moved(refused = false, emptyList(), fits = Fits(intake, emptyList(), noticed.toList()))
    }

    /** Nobody asks the writer about these, so they stand among what the studio wonders about. The promise goes all the same. */
    @Test
    fun aGuessThatIsNoQuestionTakesThePromiseAwayToo() {
        val codes =
            mapOf(
                "STORY_WATCH_UNFAIR" to false,
                "STORY_LEAK_UNFAIR" to false,
                "BIND_FIELD_INVALID" to true,
                "BIND_INVALID" to true,
            )
        for ((code, playable) in codes) {
            val page = MovePage(fits(Doubt(code, SourceRef("e1.bind.toml", 1))))
            assertEquals(playable, page.headline.startsWith("It can be played tonight."), code)
            assertTrue("\"playable\": $playable" in page.json(), code)
        }
    }

    /** Each of these alone takes the promise back. */
    @Test
    fun theRobotSaysYesOnlyWhenEveryEveningCameToItsEnd() {
        val good = SimSummary(episodes = 2, runs = 300, faults = 0, softLocks = 0)
        assertTrue(PlayTonight.cameToItsEnd(good))
        assertTrue(PlayTonight.cameToItsEnd(good.copy(failures = SimulationFailures(rules = 1))), "her own rule")
        val bad =
            listOf(
                good.copy(episodes = 0),
                good.copy(faults = 1),
                good.copy(softLocks = 1),
                good.copy(failures = SimulationFailures(invariants = 1)),
            )
        for (one in bad) assertFalse(PlayTonight.cameToItsEnd(one), "$one")
    }

    @Test
    fun aTitleInWhichARobotGetsStuckIsNotForTonight() {
        val moved = fits()
        assertTrue(MovePage(moved).headline.startsWith("It can be played tonight."))
        val page = MovePage(moved, stuck = true)
        assertFalse("tonight" in page.text(), page.headline)
        assertTrue("\"playable\": false" in page.json())
    }

    /** Mostly it is only a warning. Where it kept the chapters out, "he can only guess" would be the wrong thing to read. */
    @Test
    fun aQuestionThatKeptTheChaptersOutStopsTheEvening() {
        val doubt = Doubt("STORY_ANSWER_ABSENT", SourceRef("e1.txt", 1))
        for (refused in listOf(true, false)) {
            val page = MovePage(Moved(refused, Questions { null }.of(listOf(doubt))))
            assertEquals(refused, "This stops the evening." in page.text())
            assertEquals(!refused, "If nobody answers:" in page.text())
            assertTrue("\"stops\": $refused" in page.json())
        }
    }

    /** By then the chapters are in. To say that nothing has changed would send her to look for a fault that is not there. */
    @Test
    fun whenOnlyThePageCannotBeWrittenItSaysThatTheChaptersAreIn() {
        chapter("10:00 Rue: Are you there?\n10:02 ME: Yes.")
        val reports = root.resolve("build").createDirectories().resolve("reports")
        reports.writeText("a file where the folder should be")
        val (code, said) = intake()
        assertEquals(CONTENT_ERROR, code)
        assertTrue(said.single().startsWith("The chapters have moved in."), "$said")
        assertTrue(root.resolve("titles/lamp/seasons/s1/e1.txt").exists())
        assertTrue(intake("--dry-run").second.first().startsWith("The chapters fit."))
        root.resolve("drafts/e1.txt").writeText("Hello")
        assertTrue(intake().second.single().startsWith("The chapters could not move in. Nothing has changed."))
    }
}
