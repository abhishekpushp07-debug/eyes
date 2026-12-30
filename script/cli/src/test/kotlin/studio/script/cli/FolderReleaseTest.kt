package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** `studioc compile`, as the writer types it: a draft tells him of a folder without a phone, and a release is not built with it. */
internal class FolderReleaseTest {
    @get:Rule val temporary = TemporaryFolder()

    private val root: Path by lazy { temporary.root.toPath() }

    /** The practice title of three phones with a slip in a drawer. What it lacks for a release otherwise is settled. */
    private val title: Path by lazy {
        root.resolve("titles/three").also { copy ->
            check(
                Fixtures
                    .repoRoot()
                    .resolve("titles/_fixtures/three")
                    .toFile()
                    .copyRecursively(copy.toFile()),
            )
            copy.resolve("book/needs.toml").writeText(NEEDS.joinToString("\n") { "[[need]]\nwhat = \"$it\"\n$SETTLED" })
            copy.resolve("title.toml").appendText(FILES)
            copy.resolve("files.toml").writeText(DRAWER)
            copy.resolve("seasons/s1/e1.bind.toml").appendText(SLIP)
        }
    }

    /** The code, and what was said to be wrong. */
    private fun compile(vararg flags: String): Pair<Int, List<String>> {
        root.resolve("build").toFile().deleteRecursively()
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf("compile", "three", *flags), root, it) }
        return code to "$output".lines().filter { ": error " in it || "files.toml" in it }
    }

    private fun isBuilt() = Files.exists(root.resolve("build/titles/three/title.pack"))

    @Test
    fun aFolderWithoutAPhoneStopsTheRelease() {
        val phones = title.resolve("book/phones.toml")
        val written = phones.readText()
        val (drafted, warned) = compile()
        assertEquals(listOf(SUCCESS, 1, true), listOf(drafted, warned.size, isBuilt()), "$warned")
        val (released, stopped) = compile("--release")
        assertEquals(listOf(CONTENT_ERROR, 1, false), listOf(released, stopped.size, isBuilt()), "$stopped")
        for ((said, word) in listOf(warned.single() to "warning", stopped.single() to "error")) {
            assertContains(said, "files.toml:3: $word BIND_PHONE_INVALID")
            assertContains(said, "folders = [\"drawer\"]")
            assertContains(said, "ash, kit, nell")
        }
        phones.writeText(written.replace("owner = \"kit\"", "owner = \"kit\"\nfolders = [\"drawer\"]"))
        assertEquals(SUCCESS to emptyList(), compile("--release"))
        assertEquals(true, isBuilt())
    }

    private companion object {
        val NEEDS =
            listOf("the phone goes to another hand", "what came while a phone lay away", "one message on two phones")
        const val SETTLED = "met = \"text\"\nwhy = \"It is only a practice title\"\nby = \"S02\"\n"
        const val FILES = "\n[[apps]]\nid = \"files\"\nkind = \"files\"\nlabel = \"Files\"\n"
        const val SLIP = "\n[[doc]]\nid = \"slip\"\ntemplate = \"typed\"\npages = [\"One key, one box\"]\n"
        val DRAWER =
            """
            # What lies on the phones.
            [[folder]]
            id = "drawer"
            name = "Drawer"
            [[file]]
            id = "slip"
            folder = "drawer"
            name = "Slip"
            kind = "document"
            date = "3 Mar 2030"
            doc = "slip"
            visibleFrom = "always"
            """.trimIndent()
    }
}
