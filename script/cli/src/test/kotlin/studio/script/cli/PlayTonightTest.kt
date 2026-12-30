package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.cli.story.PlayTonight
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** From the folder with the chapters to the line that puts them on a phone, and never a promise that does not hold. */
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
}
