package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** What a writer reads who puts a face into a call. */
internal class FilmCheckTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun checkNamesWhoeverIsFilmedWithoutAYesAndListsTheSeconds() {
        val copy = temporary.newFolder().toPath()
        val source = Fixtures.repoRoot().resolve("titles/_fixtures/p64")
        source.toFile().copyRecursively(copy.toFile(), overwrite = true)
        val binding = copy.resolve("seasons/s1/e1.bind.toml")
        Files.writeString(binding, Files.readString(binding).replace("kept = true\n", "kept = true\n$FACE"))
        val (refused, told) = check(copy.toString())
        assertEquals(CONTENT_ERROR, refused, told)
        assertContains(told, "BIND_CALL_INVALID Orla is on film without the owner's yes")

        val cast = copy.resolve("cast.toml")
        Files.writeString(cast, Files.readString(cast).replace("name = \"Orla\"\n", "name = \"Orla\"\nfilmed = true\n"))
        val (allowed, listed) = check(copy.toString())
        assertEquals(SUCCESS, allowed, listed)
        assertContains(listed, "s1 e1 Orla, line 11: 0 to 0 seconds of film on a road, 0 seconds in 1 clips, 1 without")
        assertFalse("seconds of film" in check("p64").second, "A call that is only kept has nothing to film")
    }

    private fun check(title: String): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf("check", title), Fixtures.repoRoot(), it) }
        return code to output.toString(Charsets.UTF_8)
    }

    private companion object {
        const val FACE =
            """still = "orla-still"
[[call.piece]]
at = 'event("00:54 · Incoming voice call")'
clip = "orla-waits"
loop = true
"""
    }
}
