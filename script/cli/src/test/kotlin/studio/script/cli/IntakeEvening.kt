package studio.script.cli

import studio.kernel.Hash
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.Moved
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/** A writer's folder of chapters beside a studio with one title, `lamp`. */
internal class IntakeEvening(
    val root: Path,
) {
    val drafts: Path = root.resolve("drafts").createDirectories()
    val place: Path = root.resolve("titles").createDirectories().resolve("lamp")
    val season: Path = place.resolve("seasons/s1")
    var replace = emptySet<Int>()

    fun file(
        name: String,
        text: String,
    ) = drafts.resolve(name).also { it.parent.createDirectories() }.writeText(text)

    fun move(): Moved = MoveIn(Move(drafts, place, replace)).run()

    /** The command as she types it, with every line it says. */
    fun type(vararg words: String): Pair<Int, List<String>> {
        val out = ByteArrayOutputStream()
        val code = runCli(arrayOf("story", "intake", "drafts", "--into", "lamp", *words), root, PrintStream(out))
        return code to out.toString(Charsets.UTF_8).lines().filter(String::isNotEmpty)
    }

    /** Every file of the title with its sum, but for the answers she writes herself. */
    fun state(): Map<String, String> =
        place
            .toFile()
            .walk()
            .filter { it.isFile && it.name != "answers.toml" }
            .associate { it.relativeTo(place.toFile()).path to Hash.sha256(it.readBytes()).hex }

    companion object {
        fun chapter(
            number: Int,
            body: String = "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi.",
        ) = "= EP $number | Name | 3 Mar 2031 | What happens\n\n$body\n\n! 23:59 · Rue: The end\n"
    }
}
