package studio.script.cli.round

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.panel.PanelBook
import studio.panel.round.Round
import studio.panel.round.RoundReading
import studio.script.cli.PanelFolder
import studio.script.cli.refuse
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText

/**
 * One round in the owner's private folder. The doors are counted for a whole season, so the panel book may lie one folder
 * higher, where the other rounds of the season lie beside this one.
 */
internal class RoundFolder(
    private val path: Path,
) {
    val round: Round =
        when (val read = read(text(path) ?: refuse("There is no ${Round.FILE} in this folder"), earlier())) {
            is RoundReading.Whole -> read.round
            is RoundReading.Refused -> refuse("${Round.FILE}, ${read.field}: ${read.why}")
        }

    /** As the robots left it, or nothing when they have not played yet. */
    val robots: String? = path.resolve(RobotsReport.FILE).takeIf(Files::isRegularFile)?.readText()

    val book: PanelBook? =
        listOfNotNull(path, path.parent).map(::PanelFolder).firstOrNull(PanelFolder::hasBook)?.book()

    private fun earlier(): Map<Path, String> =
        path.parent
            ?.listDirectoryEntries()
            .orEmpty()
            .filter { it != path && Files.isDirectory(it) }
            .mapNotNull { folder -> text(folder)?.let { folder to it } }
            .toMap()

    private fun text(folder: Path): String? = folder.resolve(Round.FILE).takeIf(Files::isRegularFile)?.readText()

    /** A round is read against the one it names, and that one against its own, down to the first. */
    private fun read(
        text: String,
        others: Map<Path, String>,
    ): RoundReading {
        val (folder, before) = number(text, "after")?.let { before(it, others) } ?: return Round.read(text)
        // Not `others - folder`: a path is a list of its own parts, and those would be taken away instead of it.
        val rest = others.filterKeys { it != folder }
        return Round.read(text, (read(before, rest) as? RoundReading.Whole)?.round)
    }

    /** A plain copy says the same and does no harm. Of two that differ only the owner knows which one was played. */
    private fun before(
        after: Int,
        others: Map<Path, String>,
    ): Pair<Path, String>? {
        val found = others.filterValues { number(it, "round") == after }.toList()
        if (found.any { it.second != found.first().second }) {
            val folders = found.map { "${it.first.fileName}" }.sorted().joinToString()
            refuse("Round $after is here more than once and not the same: $folders. Leave the one you gave out")
        }
        return found.firstOrNull()
    }

    private fun number(
        text: String,
        name: String,
    ): Int? =
        try {
            ((Json.parseToJsonElement(text) as? JsonObject)?.get(name) as? JsonPrimitive)?.intOrNull
        } catch (_: IllegalArgumentException) {
            null
        }
}
