package studio.script.compiler.book

import studio.kernel.AssetId
import studio.kernel.EpisodeClock
import studio.kernel.StoryInstant
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.FileEntry
import studio.script.compiler.bind.FileGate
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target

/** The papers the book can cite. [opened] knows where the player gets what stands behind a gate. */
internal class BookPapers(
    episodes: List<Pair<FileOrigin, SeasonEpisode>>,
    private val directory: FileDeclarations?,
    private val opened: (FileGate) -> Home?,
) {
    /** Only a record of the book itself knows its [times] better than its rows, which print no day. */
    private class Paper(
        val origin: FileOrigin,
        val block: BindingBlock,
        val times: List<StoryInstant>? = null,
    )

    private val order = episodes.map { it.first }
    private val papers =
        episodes
            .flatMap { (origin, episode) ->
                episode.bindings.overrides.documents
                    .map { origin to it }
            }.filter { (_, paper) -> paper.kind != "info" }
            .associateTo(mutableMapOf()) { (origin, it) -> (it.kind to it.id) to Paper(origin, it.block) }

    /** The one file of the directory that shows the log [id]. */
    fun showing(id: String): FileEntry? = directory?.files?.singleOrNull { it.link.key == "log" && it.link.value == id }

    /** A record that the book itself writes. False when there is a log of that name already. */
    fun add(
        record: BindingBlock,
        origin: FileOrigin,
        times: List<StoryInstant>,
    ): Boolean = papers.putIfAbsent("log" to record["id"].orEmpty(), Paper(origin, record, times)) == null

    /**
     * The first episode in which the player can hold it and the phone can read it. A phone reads a paper only in the
     * episode that binds it, so one that opens later is lost.
     */
    fun home(
        entry: FileEntry,
        no: (String) -> Nothing?,
    ): Home? {
        val open = opened(entry.gate) ?: return no(NEVER)
        val bound = papers[entry.link.key to entry.link.value]?.origin ?: return open
        return when {
            bound == open.origin -> {
                open
            }

            order.indexOf(bound) > order.indexOf(open.origin) -> {
                Home(bound)
            }

            else -> {
                val late = "episode ${open.origin.episode}"
                no(
                    "${entry.id} is bound in episode ${bound.episode} and opens in $late, where nobody can keep a " +
                        "line of it. Stand the fact on the clue that opens it, or bind the paper in $late",
                )
            }
        }
    }

    /** Whether the directory has such a paper: "log" for rows with times, "doc" for lines. */
    fun paper(
        kind: String,
        id: String,
    ): AssetId? = entry(kind, id)?.id

    fun names(kind: String): String =
        directory
            ?.files
            .orEmpty()
            .filter { it.link.key == kind }
            .joinToString { it.id.value }
            .ifEmpty { "none" }

    fun row(
        inside: String,
        no: (String) -> Nothing?,
    ): Found? {
        val entry = entry("log", inside, no) ?: return null
        val paper = papers["log" to entry.link.value]
        val table = FileContent.Log.Table.read(paper?.block?.data)
        val rows = table?.rows.orEmpty()
        val index = inside.index()
        val row = rows.getOrNull(index) ?: return no("${entry.id} has the rows 1 to ${rows.size}")
        val times = paper?.times ?: EpisodeClock.assign(entry.details.date, rows.map { it.time }).value
        val home = home(entry, no) ?: return null
        return Found(LogRowTarget(entry.id, index.inc()), home, row.label, at = times[index], paper = entry.id)
    }

    fun line(
        inside: String,
        no: (String) -> Nothing?,
    ): Found? {
        val entry = entry("doc", inside, no) ?: return null
        val pages = papers["doc" to entry.link.value]?.block?.strings("pages")
        val lines = pages.orEmpty().flatMap { it.lines() }
        val index = inside.index()
        val words = lines.getOrNull(index) ?: return no("${entry.id} has the lines 1 to ${lines.size}")
        if (words.isBlank()) return no("Line ${index.inc()} of ${entry.id} is empty. Count the empty lines too")
        val home = home(entry, no) ?: return null
        return Found(Target.Line(entry.id, index.inc()), home, words, day = entry.details.date, paper = entry.id)
    }

    private fun entry(
        kind: String,
        inside: String,
        no: (String) -> Nothing?,
    ): FileEntry? {
        val id = inside.substringBefore(',').trim()
        return entry(kind, id) ?: no("files.toml has no $kind \"$id\". It has ${names(kind)}")
    }

    private fun entry(
        kind: String,
        id: String,
    ): FileEntry? =
        AssetId
            .of(id)
            .getOrNull()
            ?.let { directory?.byId?.get(it) }
            ?.takeIf { it.link.key == kind }

    private fun String.index(): Int = (substringAfter(',', "").trim().toIntOrNull() ?: NONE).dec()

    private companion object {
        const val NONE = 0
        const val NEVER = "The player never gets this paper. Check its visibleFrom in files.toml"
    }
}
