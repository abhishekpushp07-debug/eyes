package studio.script.compiler.book

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EpisodeClock
import studio.kernel.Fold
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.FileDeclarations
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
    val papers = BookPapers(episodes.map { (tree, episode) -> tree.origin(episode) to episode }, directory, ::opened)

    /** [no] hears what is wrong and what to write instead. */
    fun find(
        raw: String,
        no: (String) -> Nothing?,
    ): Found? {
        val inside = raw.substringAfter('(', "").removeSuffix(")")
        return when (raw.substringBefore('(').takeIf { raw.endsWith(')') }) {
            "message" -> message(raw, no)
            "pin" -> clue(inside.trim(), no)
            "row" -> papers.row(inside, no)
            "line" -> papers.line(inside, no)
            else -> no("Write message(thread, 21:05, \"first words\"), pin(P01), row(file, 3) or line(file, 3)")
        }
    }

    fun date(origin: FileOrigin): StoryDate = checkNotNull(dates[origin])

    /** The middle of the day on which the episode of [home] plays. */
    fun noon(home: Home): StoryInstant = StoryInstant(date(home.origin), StoryClock(NOON))

    /** Where the player gets a file, whether his phone can read it there or not. */
    private fun opened(gate: FileGate): Home? =
        when (gate) {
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
        val searched = Fold.normalize(shown)
        if (searched.isEmpty()) return no(WORDLESS)
        val twin = place.twin(item, searched)
        if (twin !=
            null
        ) {
            return no("Line ${twin.ref.line} reads the same to the phone and could be taken for it. $BY_CLUE")
        }
        return Found(
            Target.Message(thread, shown),
            Home(tree.origin(episode), item.ref),
            shown,
            at = tree.resolved.times[item.ref].takeIf { ':' in item.time },
            by = tree.resolved.speakers[item.ref],
        ).takeIf { it.at != null } ?: no(NO_MINUTE)
    }

    /** Another message of the thread that the phone finds by [searched] too: its search knows no vowel signs. */
    private fun Pair<SeasonTree, SeasonEpisode>.twin(
        item: Item.Message,
        searched: String,
    ): Item.Message? {
        val contexts = first.resolved.contexts
        return second.ast
            ?.items
            .orEmpty()
            .filterIsInstance<Item.Message>()
            .find { it !== item && contexts[it.ref] == contexts[item.ref] && searched in Fold.normalize(it.text) }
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

    private fun anchored(
        place: Pair<SeasonTree, SeasonEpisode>,
        gate: FileGate.Point,
    ): Home? {
        val (tree, episode) = place
        val item = Anchors(tree, episode, directory).at(gate.anchor, HERE).getOrNull() ?: return null
        return Home(tree.origin(episode), item.ref)
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val NOON = 720
        val HERE = SourceRef("book", ONE)
        const val NONE_SUCH =
            "No line of the script begins so. Copy its first words, as in " +
                "message(thread, 21:05, \"first words\")"
        const val MANY = "More than one line of the script begins so. Copy more of the line you mean"
        const val BY_CLUE = "Stand the fact on a clue: source = \"pin(P01)\" and at = \"1 Feb 2025 · 21:05\""
        const val NO_MINUTE = "This line has a day and no minute. $BY_CLUE"
        const val WORDLESS = "This message shows no words of its own. $BY_CLUE"
    }
}

internal fun SeasonTree.origin(episode: SeasonEpisode): FileOrigin = FileOrigin(season.id, episode.number)
