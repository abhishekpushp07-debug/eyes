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
    ): Int =
        runCatching {
            val titles = root.toAbsolutePath().normalize().resolve("titles")
            require(titles.isDirectory() && titles == titles.toRealPath())
            val moved = MoveIn(Move(root.draftFolder(folder), titles.resolve(id), replace, dry)).run()
            val tonight = PlayTonight(root, id)
            val stuck = !dry && !moved.stopped && !tonight.reachesTheEnd()
            val page = MovePage(moved, dry, stuck)
            output.appendLine(page.headline)
            if (!dry) report(root, titles.resolve(id), page, moved.stopped, output)
            if (dry) output.print(page.text().substringAfter('\n'))
            if (moved.stopped || stuck) return CONTENT_ERROR
            if (play) output.appendLine("To play it, connect the phone and type: ${tonight.install}")
            SUCCESS
        }.getOrElse {
            // The fault itself may hold a line of the story.
            output.appendLine(
                "The chapters could not move in. Nothing has changed. Check the folder and the name of the title.",
            )
            CONTENT_ERROR
        }

    /** Beside the other reports on this title. None of it belongs into the repository. */
    private fun report(
        root: Path,
        place: Path,
        page: MovePage,
        stopped: Boolean,
        output: PrintStream,
    ) {
        val reports = root.resolve("build/reports/titles/$id").createDirectories()
        reports.resolve("intake.md").writeText(page.text())
        reports.resolve("intake.json").writeText(page.json())
        output.appendLine("The page: $reports/intake.md")
        val source = if (stopped) null else ManifestReader.read(place).getOrNull()
        source?.let { writeBranches(it, reports, words = false, output) }
    }

    companion object {
        const val INTO = "--into"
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
