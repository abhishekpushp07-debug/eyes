package studio.script.cli.round

import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.assertTrue

/** A copy of the practice title that a test may change. */
internal class PracticeRound {
    val title: Path = Files.createTempDirectory("round-title-")
    private val box = Fixtures.repoRoot().resolve("titles/_fixtures/box")

    init {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        mini.toFile().copyRecursively(title.toFile(), overwrite = true)
    }

    /** [from] is one of the pictures of the box. */
    fun picture(
        from: String,
        name: String,
        folder: String = "img/e2",
        standIn: Boolean = true,
    ) {
        val target = Files.createDirectories(title.resolve("assets/$folder"))
        target.resolve("$name.webp").writeBytes(box.resolve("$from.webp").readBytes())
        target.resolve("$name.asset.toml").writeText("licence = \"CC0\"\nstand_in = $standIn\n")
    }

    /** Photos named "The <name>", sent after the first line that begins with [after]. */
    fun photos(
        episode: String,
        after: String,
        vararg names: String,
    ) {
        val file = "seasons/s1/$episode.story"
        val line =
            title
                .resolve(file)
                .readText()
                .lines()
                .first { it.startsWith(after) }
        change(file, "$line\n", "$line\n" + names.joinToString("") { "$after: [photo] The $it\n" })
        for (name in names) bind(episode, photo(name), name)
    }

    /** Words for somebody who cannot see it. */
    fun describe(
        episode: String,
        name: String,
    ) = change(BINDINGS.format(episode), "at = '${photo(name)}'\n", "at = '${photo(name)}'\nalt = \"The $name.\"\n")

    private fun photo(name: String) = "message(nell,\"[photo] The $name\")"

    fun bind(
        episode: String,
        at: String,
        name: String,
    ) = title
        .resolve(BINDINGS.format(episode))
        .appendText("\n[[art]]\nat = '$at'\nassets = [\"$name\"]\n")

    fun change(
        file: String,
        old: String,
        new: String,
    ) {
        val path = title.resolve(file)
        val text = path.readText()
        assertTrue(old in text, "$file has no $old")
        path.writeText(text.replaceFirst(old, new))
    }

    private companion object {
        const val BINDINGS = "seasons/s1/%s.bind.toml"
    }
}
