package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.concurrent.thread
import kotlin.test.assertContains

/** The writer leaves the page running all evening, and the folder lies on a stick or is kept in step with a phone. */
class PanelWatchPageTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun aFolderThatIsAwayForAMomentDoesNotEndTheEvening() {
        val evening = PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath())
        val output = ByteArrayOutputStream()
        val words = arrayOf("panel", "page", "${evening.folder}", "${evening.title}", "--watch")
        val watch = thread { runCli(words, evening.folder, PrintStream(output, true)) }
        until { "0 files" in "$output" }
        val away = temporary.root.toPath().resolve("away")
        Files.move(evening.folder, away)
        until { "Not yet: a file could not be read" in "$output" }
        Files.move(away, evening.folder)
        evening.player("3, left, Someone just returned")
        until { "1 file:" in "$output" }
        watch.interrupt()
        watch.join()
        assertContains(evening.page, "1 so far.")
    }
}
