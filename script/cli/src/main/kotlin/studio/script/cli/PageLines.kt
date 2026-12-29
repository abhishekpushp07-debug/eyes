package studio.script.cli

import studio.panel.PanelDay
import studio.panel.PanelLine
import studio.panel.PanelRecord
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Finds the writer's own line for a place in a build, and says where it is. */
internal class PageLines(
    private val sheets: List<ScriptSheet>,
) {
    private fun sheet(at: PanelLine): ScriptSheet? = sheets.find { it.holds(at) }

    private fun row(at: PanelLine): ScriptRow? = sheet(at)?.row(at)

    fun known(at: PanelLine): Boolean = row(at) != null

    /** All operations of one line are one place. */
    fun placed(at: PanelLine): PanelLine = row(at)?.let { at.copy(line = it.steps.first()) } ?: at

    /** The last operation of the same line. */
    fun until(at: PanelLine): Int {
        val steps = row(at)?.steps.orEmpty().toSet()
        return generateSequence(at.line) { it.inc() }.takeWhile { it == at.line || it in steps }.last()
    }

    fun clock(at: PanelLine): String = row(at)?.clock.orEmpty()

    fun title(at: PanelLine): String {
        val number = if (at.season > FIRST) "Season ${at.season}, episode ${at.episode}" else "Episode ${at.episode}"
        return listOfNotNull(number, sheet(at)?.name?.takeIf(String::isNotEmpty)).joinToString(": ")
    }

    /** `in episode 1 at 23:50, line 23`; the number is the one his editor shows. */
    fun where(at: PanelLine): String {
        val row = row(at) ?: return "in episode ${at.episode}, step ${at.line}"
        val time = if (row.clock.isEmpty()) "" else " at ${row.clock}"
        return "in episode ${at.episode}$time, line ${row.number}"
    }

    fun id(at: PanelLine): String = "p${at.season}-${at.episode}-${at.edition}-${at.line}"

    fun link(at: PanelLine): String {
        val text = row(at)?.let { "<q>${it.text.safe()}</q>" }.orEmpty()
        return "<a href=\"#${id(at)}\">$text<small>${where(at).safe()}</small></a>"
    }

    fun sentences(at: PanelLine): PanelSentences {
        val sheet = sheet(at)
        val row = sheet?.row(at)
        return PanelSentences { if (row == null) null else sheet.option(row, it) }
    }
}

/** What one player did at one line, on the way through. */
internal class PageStep(
    val at: PanelLine,
    val told: String,
)

internal class PageRoad(
    val name: String,
    records: List<PanelRecord>,
    lines: PageLines,
) {
    val steps: List<PageStep> =
        records.runs { lines.placed(it.at) }.mapNotNull { here ->
            val at = lines.placed(here.first().at)
            val told = lines.sentences(at).of(here, here.last() === records.last())
            if (told.isEmpty()) null else PageStep(at, "${here.first().day.spoken()}: ${told.joinToString("; ")}")
        }
}

/** Neighbours that are alike in [key], together and in their order. */
internal fun <T, K> List<T>.runs(key: (T) -> K): List<List<T>> =
    fold(mutableListOf<MutableList<T>>()) { runs, one ->
        val last = runs.lastOrNull()
        if (last != null && key(last.last()) == key(one)) last.add(one) else runs.add(mutableListOf(one))
        runs
    }

private const val FIRST = 1

private val calendar = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

internal fun PanelDay.spoken(): String = LocalDate.ofEpochDay(number.toLong()).format(calendar)

internal fun Int.of(thing: String): String = "$this $thing${if (this == FIRST) "" else "s"}"

/** Text that somebody else wrote stays text, wherever on the page it stands. */
internal fun String.safe(): String =
    replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
