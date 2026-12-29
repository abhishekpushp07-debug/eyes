package studio.script.compiler.book

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EpisodeClock
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.FileEntry
import studio.script.compiler.bind.FileGate
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target

/** Where the player can first lay his hand on a thing. Without a [line] he has it from the beginning. */
internal data class Home(
    val origin: FileOrigin,
    val line: SourceRef? = null,
)

/**
 * A thing of the story that says something about a time. [at] is the minute printed on it, [day] the day of a paper
 * whose words the writer has to read himself, [by] the one who wrote it, [paper] the file it stands in.
 */
@Suppress("LongParameterList")
internal data class Found(
    val target: Target,
    val home: Home,
    val words: String,
    val at: StoryInstant? = null,
    val day: StoryDate? = null,
    val by: ContactId? = null,
    val paper: AssetId? = null,
)

/** Finds what a line of the book points at, in every episode of the title. */
internal class BookSources(
    trees: List<SeasonTree>,
    private val directory: FileDeclarations?,
) {
    private val episodes = trees.flatMap { tree -> tree.episodes.filter { it.ast != null }.map { tree to it } }
    val order: List<FileOrigin> = episodes.map { (tree, episode) -> tree.origin(episode) }
    private val dates = episodes.associate { (tree, episode) -> tree.origin(episode) to episode.ast?.date }
    private val papers =
        episodes
            .flatMap { it.second.bindings.overrides.documents }
            .filter { it.kind != "info" }
            .associateTo(mutableMapOf()) { (it.kind to it.id) to it.block }

    /** [no] hears what is wrong and what to write instead. */
    fun find(
        raw: String,
        no: (String) -> Nothing?,
    ): Found? {
        val inside = raw.substringAfter('(', "").removeSuffix(")")
        return when (raw.substringBefore('(').takeIf { raw.endsWith(')') }) {
            "message" -> message(raw, no)
            "pin" -> clue(inside.trim(), no)
            "row" -> file("log", inside, no) { row(it, inside.number(), no) }
            "line" -> file("doc", inside, no) { line(it, inside.number(), no) }
            else -> no("Write message(thread, 21:05, \"first words\"), pin(P01), row(file, 3) or line(file, 3)")
        }
    }

    fun date(origin: FileOrigin): StoryDate = checkNotNull(dates[origin])

    /** The one file of the directory that shows the log [id]. */
    fun showing(id: String): FileEntry? = directory?.files?.singleOrNull { it.link.key == "log" && it.link.value == id }

    fun home(entry: FileEntry): Home? =
        when (val gate = entry.gate) {
            FileGate.Always -> {
                order.firstOrNull()?.let(::Home)
            }

            is FileGate.Pin -> {
                home(gate.id)
            }

            is FileGate.Point -> {
                episodes.filter { it.second.number == gate.episode }.firstNotNullOfOrNull {
                    anchored(
                        it,
                        gate,
                    )
                }
            }
        }

    /** A paper that the book itself writes. False when there is one of that name already. */
    fun add(
        kind: String,
        paper: BindingBlock,
    ): Boolean = papers.putIfAbsent(kind to paper["id"].orEmpty(), paper) == null

    /** Whether the directory has such a paper: "log" for rows with times, "doc" for lines. */
    fun paper(
        kind: String,
        id: String,
    ): AssetId? =
        AssetId.of(id).getOrNull()?.takeIf {
            directory
                ?.byId
                ?.get(it)
                ?.link
                ?.key == kind
        }

    fun papers(kind: String): String =
        directory
            ?.files
            .orEmpty()
            .filter {
                it.link.key == kind
            }.joinToString { it.id.value }

    private fun message(
        raw: String,
        no: (String) -> Nothing?,
    ): Found? {
        val tries = episodes.map { it to Anchors(it.first, it.second, directory).at(raw, HERE) }
        val hits = tries.mapNotNull { (place, hit) -> (hit.getOrNull() as? Item.Message)?.let { place to it } }
        val many = tries.any { (_, hit) -> hit.problemsOrEmpty().any { it.code == ProblemCode.BIND_ANCHOR_AMBIGUOUS } }
        if (many || hits.size > ONE) return no(MANY)
        val (place, item) = hits.singleOrNull() ?: return no(NONE_SUCH)
        val (tree, episode) = place
        val thread = ThreadId(raw.substringAfter('(').substringBefore(',').trim())
        // A phone draws a tag like [photo] and never shows it as a word.
        val shown = episode.media[item.ref]?.caption ?: item.text
        val words = Fold.normalize(shown)
        if (words.isEmpty()) return no(WORDLESS)
        val twin = place.twin(item, words)
        if (twin != null) return no("Line ${twin.ref.line} holds the same words and could be taken for it. $BY_CLUE")
        return Found(
            Target.Message(thread, words),
            Home(tree.origin(episode), item.ref),
            shown,
            at = tree.resolved.times[item.ref].takeIf { ':' in item.time },
            by = tree.resolved.speakers[item.ref],
        ).takeIf { it.at != null } ?: no(NO_MINUTE)
    }

    /** Another message of the thread that says all of [words] too. The player's phone could not tell the two apart. */
    private fun Pair<SeasonTree, SeasonEpisode>.twin(
        item: Item.Message,
        words: String,
    ): Item.Message? {
        val contexts = first.resolved.contexts
        return second.ast
            ?.items
            .orEmpty()
            .filterIsInstance<Item.Message>()
            .find { it !== item && contexts[it.ref] == contexts[item.ref] && words in Fold.normalize(it.text) }
    }

    private fun clue(
        id: String,
        no: (String) -> Nothing?,
    ): Found? {
        val pin = PinId(id)
        val home = home(pin) ?: return no("No clue of the script is called $id")
        val card = episodes.firstNotNullOf { (tree, _) -> tree.pins.pins[pin] }.pin
        return Found(Target.Pin(pin), home, card.title)
    }

    private fun home(pin: PinId): Home? =
        episodes.firstNotNullOfOrNull { (tree, _) ->
            tree.pins.pins[pin]?.let { Home(FileOrigin(tree.season.id, it.episode), it.pin.ref) }
        }

    private fun file(
        kind: String,
        inside: String,
        no: (String) -> Nothing?,
        read: (FileEntry) -> Found?,
    ): Found? {
        val id = inside.substringBefore(',').trim()
        val entry = paper(kind, id)?.let { directory?.byId?.get(it) }
        return if (entry ==
            null
        ) {
            no("files.toml has no $kind \"$id\". It has ${papers(kind).ifEmpty { "none" }}")
        } else {
            read(entry)
        }
    }

    private fun row(
        entry: FileEntry,
        number: Int?,
        no: (String) -> Nothing?,
    ): Found? {
        val rows =
            FileContent.Log.Table
                .read(papers["log" to entry.link.value]?.data)
                ?.rows
                .orEmpty()
        val row = rows.getOrNull(number.index()) ?: return no("${entry.id} has the rows 1 to ${rows.size}")
        val times = EpisodeClock.assign(entry.details.date, rows.map { it.time }).value
        val home = home(entry) ?: return no(NEVER)
        val target = LogRowTarget(entry.id, number.index().inc())
        return Found(target, home, row.label, at = times[number.index()], paper = entry.id)
    }

    private fun line(
        entry: FileEntry,
        number: Int?,
        no: (String) -> Nothing?,
    ): Found? {
        val lines = papers["doc" to entry.link.value]?.strings("pages").orEmpty().flatMap { it.lines() }
        val words = lines.getOrNull(number.index()) ?: return no("${entry.id} has the lines 1 to ${lines.size}")
        val home = home(entry) ?: return no(NEVER)
        val target = Target.Line(entry.id, number.index().inc())
        return Found(target, home, words, day = entry.details.date, paper = entry.id)
    }

    private fun anchored(
        place: Pair<SeasonTree, SeasonEpisode>,
        gate: FileGate.Point,
    ): Home? {
        val (tree, episode) = place
        val item = Anchors(tree, episode, directory).at(gate.anchor, HERE).getOrNull() ?: return null
        return Home(tree.origin(episode), item.ref)
    }

    private fun String.number(): Int? = substringAfter(',', "").trim().toIntOrNull()

    private fun Int?.index(): Int = (this ?: NONE).dec()

    private companion object {
        const val NONE = 0
        const val ONE = 1
        val HERE = SourceRef("book", ONE)
        const val NONE_SUCH =
            "No line of the script begins so. Copy its first words, as in " +
                "message(thread, 21:05, \"first words\")"
        const val MANY = "More than one line of the script begins so. Copy more of the line you mean"
        const val NEVER = "The player never gets this paper. Check its visibleFrom in files.toml"
        const val BY_CLUE = "Stand the fact on a clue: source = \"pin(P01)\" and at = \"1 Feb 2025 · 21:05\""
        const val NO_MINUTE = "This line has a day and no minute. $BY_CLUE"
        const val WORDLESS = "This message shows no words of its own. $BY_CLUE"
    }
}

internal fun SeasonTree.origin(episode: SeasonEpisode): FileOrigin = FileOrigin(season.id, episode.number)
