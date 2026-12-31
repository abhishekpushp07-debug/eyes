package studio.script.cli.story

import studio.kernel.TitleId
import studio.script.cli.CONTENT_ERROR
import studio.script.cli.SUCCESS
import studio.script.cli.draftFolder
import studio.script.cli.writeBranches
import studio.script.compiler.read.ManifestReader
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.isDirectory
import kotlin.io.path.writeText

/** `studioc story intake <folder> --into <id> [--replace e2,e3] [--dry-run | --play]`. */
internal class MoveCommand private constructor(
    private val folder: String,
    private val id: String,
    private val replace: Set<Int>,
    private val dry: Boolean,
    private val play: Boolean,
) {
    fun run(
        root: Path,
        output: PrintStream,
    ): Int {
        val titles = root.toAbsolutePath().normalize().resolve("titles")
        val moved =
            runCatching {
                require(titles.isDirectory() && titles == titles.toRealPath())
                MoveIn(Move(root.draftFolder(folder), titles.resolve(id), replace, dry)).run()
            }.getOrElse {
                // The fault itself may hold a line of the story.
                output.appendLine(
                    "$FAILED Check the folder, the name of the title and the room on the disk. If another window " +
                        "is at work on it, or you saved a file of the title just now, type the same again.",
                )
                return CONTENT_ERROR
            }
        return runCatching { tell(moved, root, output) }.getOrElse {
            output.appendLine(if (dry || moved.refused) "$FAILED The page could not be written." else HALF)
            CONTENT_ERROR
        }
    }

    private fun tell(
        moved: Moved,
        root: Path,
        output: PrintStream,
    ): Int {
        // What it said about the state before must not outlive it, even when the disk takes no new one.
        if (!dry) pages(root).forEach { it.deleteIfExists() }
        val tonight = PlayTonight(root, id)
        val stuck = !dry && !moved.refused && !tonight.reachesTheEnd()
        val page = MovePage(moved, dry, stuck)
        if (dry) output.print(page.text()) else report(root, page, moved.refused, output)
        if (moved.refused || moved.unfair || stuck) return CONTENT_ERROR
        if (play) output.appendLine("To play it, connect the phone and type: ${tonight.install}")
        return SUCCESS
    }

    /** Beside the other reports on this title. None of it belongs into the repository. */
    private fun report(
        root: Path,
        page: MovePage,
        refused: Boolean,
        output: PrintStream,
    ) {
        val (text, json) = pages(root)
        val reports = text.parent.createDirectories()
        text.writeText(page.text())
        json.writeText(page.json())
        // Said last, for whoever reads only the first line goes by it.
        output.appendLine(page.headline)
        page.found?.let(output::appendLine)
        output.appendLine("The page: $text")
        val source = if (refused) null else ManifestReader.read(root.resolve("titles/$id")).getOrNull()
        source?.let { writeBranches(it, reports, words = false, output) }
    }

    private fun pages(root: Path) = listOf("md", "json").map { root.resolve("build/reports/titles/$id/intake.$it") }

    companion object {
        const val INTO = "--into"
        private const val FAILED = "The chapters could not move in. Nothing has changed."
        private const val HALF =
            "The chapters have moved in. The page or the packs for the phone could not be written. " +
                "Is the disk full? Make room and type the same again."
        private const val PLACES = "--into (?<into>\\S+)|--replace (?<replace>e\\d+(?:,e\\d+)*)"
        private val option = Regex(" (?:$PLACES|(?<dry>--dry-run)|(?<play>--play))")
        private val number = Regex("[0-9]+")
        private const val FOLDER = 1

        /** Null when the words make no sense, or when they do not ask for a title. */
        fun of(words: List<String>): MoveCommand? {
            val folder = words.firstOrNull()?.takeUnless { it.isBlank() || it.startsWith("--") } ?: return null
            val rest = words.drop(FOLDER).joinToString("") { " $it" }
            val given = option.findAll(rest).toList()

            fun one(name: String): String? = given.mapNotNull { it.groups[name]?.value }.singleOrNull()
            val (into, replace, dry, play) = listOf("into", "replace", "dry", "play").map(::one)
            // Nothing beside the options, and none of them twice.
            if (option.replace(rest, "").isNotEmpty() ||
                listOfNotNull(into, replace, dry, play).size != given.size ||
                (dry != null && play != null)
            ) {
                return null
            }
            if (into == null || TitleId.of(into).getOrNull() == null) return null
            return MoveCommand(
                folder,
                into,
                number.findAll(replace.orEmpty()).map { it.value.toInt() }.toSet(),
                dry != null,
                play != null,
            )
        }
    }
}
