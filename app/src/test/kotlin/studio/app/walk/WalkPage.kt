package studio.app.walk

import studio.sim.walk.Reader
import java.io.File
import kotlin.math.roundToInt

/**
 * All walks of an order on one sheet: what was found, then each road as a row of small pictures. A word of the story is only
 * in the pictures. They and the page lie in [home], which is never committed.
 */
internal class WalkPage(
    private val title: String,
    private val walks: List<WalkFacts>,
    private val home: File,
) {
    fun write(sheet: String): File {
        home.mkdirs()
        return File(home, "page.html").also { it.writeText(html(sheet)) }
    }

    fun html(sheet: String): String =
        listOf("title" to title, "sum" to sum(), "found" to found(), "roads" to roads())
            .plus(listOf("minutes" to minutes(), "empty" to empty()))
            .fold(sheet) { page, (place, words) -> page.replace("{{$place}}", words) }

    private fun sum(): String {
        val evenings = walks.flatMap { it.evenings }
        val open = walks.count { it.stopped != null } + walks.sumOf { it.found.size }
        return listOf(
            "${walks.count { it.stopped == null }} of ${walks.size} walks ended",
            "${evenings.sumOf { it.stops.size }} of ${evenings.sumOf { it.answers }} stops seen",
            "$open open",
        ).joinToString(" · ")
    }

    private fun found(): String {
        val lines = walks.flatMap { walk -> listOfNotNull(walk.lost()) + walk.found.map { walk.finding(it) } }
        return if (lines.isEmpty()) {
            "<p>Nothing.</p>"
        } else {
            lines.joinToString(
                "\n",
                "<ul>\n",
                "\n</ul>",
            ) { "<li>$it</li>" }
        }
    }

    private fun WalkFacts.lost(): String? {
        val evening = stopped ?: return null
        val where =
            if (evening.stops.isEmpty()) {
                "before the first question of evening ${evening.number}"
            } else {
                evening
                    .name(
                        evening.stops.lastIndex,
                    ).let { "<a href=\"#$folder-$it\">$it</a>, or on the way to the next" }
            }
        return "<b class=\"bad\">Stopped</b> at $where · $walk. The reason is in build/walk-glass.txt."
    }

    private fun WalkFacts.finding(line: String): String {
        val stop = line.substringBefore(':')
        return "<a href=\"#$folder-$stop\">$stop</a>${line.removePrefix(stop).plain()} · $walk"
    }

    private fun roads() =
        walks.joinToString("\n") { walk ->
            walk.evenings.joinToString("\n", "<h3>${walk.walk}</h3>\n") { evening ->
                val end = if (evening.ended) "ended" else "did not end"
                val stops = evening.stops.indices.joinToString("\n") { walk.stop(evening, it) }
                "<p class=\"sum\">Evening ${evening.number} · ${evening.answers} answers · $end</p>\n" +
                    "<div class=\"road\">\n$stops\n${walk.last(evening)}</div>"
            }
        }

    private fun WalkFacts.stop(
        evening: WalkFacts.Evening,
        stop: Int,
    ): String {
        val name = evening.name(stop)
        val mark = if (found.any { it.startsWith("$name:") }) " class=\"bad\"" else ""
        val picture = evening.picture(File(folder), stop)
        return "<figure id=\"$folder-$name\"$mark>${shown(picture, name)}" +
            "<figcaption>$name ${evening.stops[stop]}</figcaption></figure>"
    }

    /** What the glass showed when the walk could not go on. */
    private fun WalkFacts.last(evening: WalkFacts.Evening): String {
        if (evening !== stopped) return ""
        return LAST.map { File(folder, it) }.filter { File(home, it.path).exists() }.joinToString("") {
            val name = it.nameWithoutExtension
            "<figure class=\"bad\">${shown(it, name)}<figcaption>$name</figcaption></figure>\n"
        }
    }

    private fun shown(
        picture: File,
        name: String,
    ) = if (File(home, picture.path).exists()) {
        "<img loading=\"lazy\" src=\"${picture.path}\" alt=\"The glass at $name\">"
    } else {
        "<div></div>"
    }

    private fun minutes(): String {
        val rows =
            walks.flatMap { walk ->
                walk.evenings.map { evening ->
                    val minutes =
                        Reader.entries.map {
                            evening.time
                                ?.of(it)
                                ?.all
                                ?.roundToInt() ?: "-"
                        }
                    listOf("${evening.number}", walk.walk) + minutes.map { "$it" }
                }
            }
        return table(listOf("Evening", "Walk") + Reader.entries.map { it.name.lowercase() }, rows)
    }

    private fun empty(): String {
        val rows =
            walks
                .flatMap { it.evenings }
                .distinctBy { it.number }
                .flatMap { evening ->
                    evening.empty.map { (kind, name) -> listOf("${evening.number}", kind, name.plain()) }
                }
        return if (rows.isEmpty()) "<p>Nothing.</p>" else table(listOf("Evening", "Kind", "Name"), rows)
    }

    private fun table(
        head: List<String>,
        rows: List<List<String>>,
    ) = rows.joinToString(
        "\n",
        "<table>\n<tr>${head.joinToString("") { "<th>$it</th>" }}</tr>\n",
        "\n</table>",
    ) { row ->
        "<tr>${row.joinToString("") { "<td>$it</td>" }}</tr>"
    }

    private fun String.plain() = replace("&", "&amp;").replace("<", "&lt;")

    companion object {
        const val SHEET = "tools/book3/walk-page.html"
        private val LAST = listOf("lost.png", "parting.png")
    }
}
