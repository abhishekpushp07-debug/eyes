package studio.script.cli

import studio.panel.PanelLine
import studio.panel.lineAt
import studio.script.compiler.checkSeason
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import java.nio.file.Files
import java.nio.file.Path

/** One line as the writer wrote it, and the operations it became in the build. An option or a page has none of its own. */
internal class ScriptRow(
    val number: Int,
    val clock: String,
    val steps: List<Int>,
    val text: String,
)

/**
 * One episode in one edition, in the writer's own words. It is kept in the private folder, because players hand in files
 * of a build while he is already changing the script: without it their lines could not be shown to him any more.
 */
internal class ScriptSheet(
    val at: PanelLine,
    val rows: List<ScriptRow>,
) {
    /** Which lines of the page belong here: all of this edition. */
    fun holds(at: PanelLine): Boolean = at.copy(line = START) == this.at

    val file: String get() = "$NAME${at.season}-${at.episode}-${at.edition}$KIND"

    /** What the writer called it, in `= EP 1 | Due Tonight | ...`. */
    val name: String
        get() =
            rows
                .first()
                .text
                .split('|')
                .getOrNull(FIRST)
                ?.trim()
                .orEmpty()

    fun text(): String =
        rows.joinToString("\n") { "${it.number}\t${it.clock}\t${it.steps.joinToString(",")}\t${it.text}" }

    fun row(at: PanelLine): ScriptRow? = rows.find { at.line in it.steps }

    private fun options(index: Int) = rows.drop(index.inc()).takeWhile { it.text.startsWith("- ") }

    /** Where the row at [index] ends for a reader: after the answers of a question, or with the line that follows. */
    fun end(index: Int): Int = index + maxOf(FIRST, options(index).size)

    /** The writer's words of the answer he listed as number [option] under the question [row]. */
    fun option(
        row: ScriptRow,
        option: Int,
    ): String? =
        options(rows.indexOf(row)).getOrNull(option)?.let { it.text.substringAfter("] ").substringBefore(" =>") }

    companion object {
        const val NAME = "script-"
        const val KIND = ".tsv"
        private const val START = 0
        private const val FIRST = 1
        private const val COLUMNS = 4
        private val time = Regex("""^(?:\* )?([0-2]\d:[0-5]\d)\b""")

        /** All episodes of the title as they are written today. */
        fun all(folder: Path): List<ScriptSheet> {
            val source = ManifestReader.read(folder).getOrNull() ?: refuse("No title can be read there: $folder")
            return source.manifest.seasons.flatMap { season ->
                checkSeason(source, season).episodes.map { of(source, it) }
            }
        }

        private fun of(
            source: TitleSource,
            episode: LoweredEpisode,
        ): ScriptSheet {
            val refs = episode.sources.refs
            val steps = refs.indices.groupBy { refs[it].line }
            var clock = ""
            val rows =
                Files.readAllLines(source.titleDir.resolve(refs.first().file)).mapIndexedNotNull { index, text ->
                    time.find(text)?.let { clock = it.groupValues.last() }
                    val number = index.inc()
                    ScriptRow(number, clock, steps[number].orEmpty(), text)
                        .takeUnless { text.isBlank() || text.startsWith("#") }
                }
            return ScriptSheet(episode.pack.lineAt(START), rows)
        }

        /** Nothing for a file that was changed by hand: its lines are then not shown, and nothing wrong is. */
        fun read(
            name: String,
            text: String,
        ): ScriptSheet? {
            val place =
                name
                    .removePrefix(NAME)
                    .removeSuffix(KIND)
                    .split('-')
                    .mapNotNull(String::toIntOrNull)
            val rows = text.lines().mapNotNull(::row)
            if (place.size != COLUMNS - FIRST || rows.isEmpty()) return null
            val (season, episode, edition) = place
            return ScriptSheet(PanelLine(season, episode, START, edition), rows)
        }

        private fun row(line: String): ScriptRow? {
            val cells = line.split('\t', limit = COLUMNS)
            if (cells.size != COLUMNS) return null
            val (number, clock, steps, text) = cells
            return ScriptRow(
                number.toIntOrNull() ?: return null,
                clock,
                steps.split(',').mapNotNull(String::toIntOrNull),
                text,
            )
        }
    }
}
