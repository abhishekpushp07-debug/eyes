package studio.script.cli.round

import studio.script.cli.everything
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

/** Whose phone he will hold, and what it looks like, nobody finds in a build before the evening on which he takes it up. */
class LaterPhoneTest {
    private val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures")
    private val picture = fixtures.resolve("box/box-front.webp")

    /** Ivy writes to him on the first evening. In the second he holds her phone. */
    private val title: Path =
        Files.createTempDirectory("round-title-").also { copy ->
            check(fixtures.resolve("three").toFile().copyRecursively(copy.toFile(), overwrite = true))
            val profile = "[phone.profile]\ncarrier = \"Pond Line\"\nwallpaper = \"pond-night\"\n"
            copy.resolve("book/phones.toml").appendText("\n[[phone]]\nid = \"ivy\"\nowner = \"ivy\"\n$profile")
            Files.copy(picture, Files.createDirectories(copy.resolve("assets/img/e2")).resolve("pond-night.webp"))
            copy.resolve("cast.toml").run {
                writeText(
                    readText().replaceFirst("[[threads]]", "[[contacts]]\nid = \"ivy\"\nname = \"Ivy\"\n\n[[threads]]"),
                )
            }
            val first = copy.resolve("seasons/s1/e1.story")
            val greeting = "@ Ivy\n09:00 Ivy: Good morning.\n@ GROUP"
            first.writeText(first.readText().replaceFirst("@ GROUP", greeting))
            val second = copy.resolve("seasons/s1/e2.story")
            val turn = "# PHONE: Ivy, from 06:35\n@ Kit\n06:36 Kit: Bring the lamp.\n"
            second.writeText(second.readText().replaceFirst("! 06:40", "$turn! 06:40"))
        }

    private val traces = listOf(String(picture.readBytes(), Charsets.ISO_8859_1), "pond-night", "Pond Line")

    private fun found(through: String): List<String> {
        val build =
            RoundTitle
                .of(title, through)
                .released.folder
                .everything()
        return traces.filter { it in build }
    }

    @Test
    fun beforeItsEveningNothingOfItIsInTheBuild() {
        assertEquals(emptyList(), found("s1/e1").map { it.take(traces.last().length) })
        assertEquals(traces, found("s1/e2"))
    }
}
