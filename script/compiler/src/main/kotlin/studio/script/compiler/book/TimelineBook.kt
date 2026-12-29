package studio.script.compiler.book

import studio.kernel.Outcome
import studio.kernel.PlaceId
import studio.kernel.SourceRef
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.Target
import studio.script.model.story.LaneFact
import studio.script.model.story.TimelineTable
import studio.script.model.story.TimelineTable.Clock
import studio.script.model.story.TimelineTable.Fact
import studio.script.model.story.TimelineTable.Lane
import studio.script.model.story.Way

/** One thing the writer says is proved, at its line [ref] of the book. */
internal class BookFact(
    val ref: SourceRef,
    val found: Found,
    val fact: Fact,
)

/** A clock that is wrong, and the place in the script where the player reads of it. */
internal class BookClock(
    val clock: Clock,
    val told: Home,
)

/** What a title's `book/timeline.toml` says, for the whole title. [table] cuts out what one episode may know. */
@Suppress("LongParameterList")
internal class TimelineBook(
    private val names: BookNames,
    private val order: List<FileOrigin>,
    val clocks: List<BookClock>,
    val facts: List<BookFact>,
    private val records: List<CallRecord>,
    private val shortest: Int?,
) {
    val lanes: List<Lane> get() = names.lanes
    val ways: List<Way> get() = names.ways
    val places: Map<PlaceId, String> get() = names.places

    /** The true minute, as the writer knows it, whether the player has read of the clock or not. */
    fun truth(fact: Fact): LaneFact = fact.laid(clocks.find { it.clock.id == fact.clock }?.clock?.offset ?: RIGHT)

    /**
     * What the player can hold in [episode]: its own things, and the clues of earlier ones, for only clues travel.
     * A clock nobody has spoken of yet is left out, so that a pack tells no more than its episode. Null without a fact.
     */
    fun table(episode: FileOrigin): TimelineTable? {
        val past = order.take(order.indexOf(episode).inc()).toSet()
        val told = clocks.filter { it.told.origin in past }
        val held =
            facts.filter {
                it.found.home.origin == episode ||
                    (it.fact.source is Target.Pin && it.found.home.origin in past)
            }
        val here = held.map { it.fact.knowing(told) }.distinct()
        if (here.isEmpty()) return null
        val used = here.mapTo(mutableSetOf()) { it.lane }
        val dials = here.mapNotNullTo(mutableSetOf()) { it.clock }
        val table =
            TimelineTable(
                lanes.filter { it.id in used },
                here,
                told.filter { it.clock.id in dials }.map { it.clock.since(it.told.origin == episode) },
                roads(here.mapNotNullTo(mutableSetOf()) { it.place }),
            )
        return if (shortest == null) table else table.copy(shortest = shortest)
    }

    /** The episode with its table, and with the names of places that no scene of its own has. */
    fun bind(pack: EpisodePack): EpisodePack {
        val table = table(FileOrigin(pack.header.season, pack.header.episode)) ?: return pack
        val named = places.filterKeys { place -> table.facts.any { it.place == place } }
        val tables = pack.tables + (TimelineTable.TABLE.name to TimelineTable.TABLE.encode(table))
        return with(pack) {
            EpisodePack(header, ops, interactions, pages, pins, named + places, assets, direction, infoPages, tables)
        }.withHashes()
    }

    /** The season with every call record laid beside the papers of the episode in which the player gets it. */
    fun papers(tree: SeasonTree): SeasonTree =
        tree.copy(
            episodes =
                tree.episodes.map { episode ->
                    val more = records.filter { it.home.origin == tree.origin(episode) }.map { it.paper }
                    val bindings = episode.bindings
                    val overrides = bindings.overrides.copy(documents = bindings.overrides.documents + more)
                    if (more.isEmpty()) episode else episode.copy(bindings = bindings.copy(overrides = overrides))
                },
        )

    /** A second name of a place counts as the place, so that a road from either is kept. */
    private fun roads(used: Set<PlaceId>): List<Way> {
        val known = used.toMutableSet()
        val doors = ways.filter { it.minutes == RIGHT }
        do {
            val more = doors.filter { (it.from in known) != (it.to in known) }.flatMap { listOf(it.from, it.to) }
        } while (known.addAll(more))
        return ways.filter { it.from in known && it.to in known }
    }

    private fun Fact.knowing(told: List<BookClock>) =
        if (told.any { it.clock.id == clock }) this else copy(clock = null)

    private fun Clock.since(now: Boolean) = if (now) this else copy(told = null)

    companion object {
        const val FILE = "book/timeline.toml"
        private const val RIGHT = 0

        fun read(
            toml: TomlSource,
            source: TitleSource,
            trees: List<SeasonTree>,
            directory: FileDeclarations?,
        ): Outcome<TimelineBook> {
            val page = BookPage(toml, FILE, TimelineCodes.INVALID)
            val book = TimelineReader(page, BookNames(page, source, trees), BookSources(trees, directory)).read()
            return if (page.problems.isEmpty()) {
                Outcome.Ok(
                    book,
                )
            } else {
                Outcome.Err(page.problems.sortedBy { it.ref?.line })
            }
        }
    }
}
