package studio.script.compiler.book

import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.PlaceId
import studio.kernel.ProblemCode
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

/** A clock that is wrong, and where the player reads of it. [heard]: the next episode may count on it. */
internal class BookClock(
    val row: BookRow,
    val clock: Clock,
    val told: Home,
    val heard: Boolean,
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

    /** Whether the player reads the messages of [sender] there without a name. */
    fun hides(
        source: Target.Message,
        sender: ContactId,
    ): Boolean = names.hides(source, sender)

    fun isBefore(
        one: FileOrigin,
        other: FileOrigin,
    ): Boolean = order.indexOf(one) < order.indexOf(other)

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
        val laid = mapOf(TimelineTable.TABLE.name to TimelineTable.TABLE.encode(table))
        val told =
            with(pack) {
                EpisodePack(header, ops, interactions, pages, pins, named + places, assets, direction, infoPages)
            }
        return told.withTables(pack.tables, laid).withHashes()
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

    /**
     * The roads between the places of this episode. A second name of a place stays out of a pack that does not use it,
     * and lends its roads to the name that the pack does use. Of two roads the shorter is enough to be there.
     */
    private fun roads(used: Set<PlaceId>): List<Way> {
        val here = used.associateWith { it }.toMutableMap()
        val doors = ways.filter { it.minutes == RIGHT }
        do {
            val before = here.size
            for (door in doors) {
                here[door.from]?.let { here.putIfAbsent(door.to, it) }
                here[door.to]?.let { here.putIfAbsent(door.from, it) }
            }
        } while (here.size > before)
        return ways
            .mapNotNull { way ->
                here[way.from]?.let { from -> here[way.to]?.let { to -> Way(from, to, way.minutes) } }
            }.filter { it.from != it.to }
            .sortedBy { it.minutes }
            .distinctBy { setOf(it.from, it.to) }
    }

    private fun Fact.knowing(told: List<BookClock>) =
        if (told.any { it.clock.id == clock }) this else copy(clock = null)

    /** A clue travels, so the board asks for it again. Everything else is known to everybody, see [unheard]. */
    private fun Clock.since(now: Boolean) = if (now || told is Target.Pin) this else copy(told = null)

    private fun TimelineTable.clock(id: String) = clocks.find { it.id == id }

    /** Whoever took the other road would be told of the clock by the next episode, as if he had read of it. */
    private fun unheard() {
        for (clock in clocks.filterNot { it.heard }) {
            val later = order.drop(order.indexOf(clock.told.origin).inc())
            val needs = later.find { table(it)?.clock(clock.clock.id) != null } ?: continue
            clock.row.say(
                "learned",
                "Not every player has read this, and episode ${needs.episode} needs the clock. Take a line outside " +
                    "of every branch, or let a clue tell it, for a clue travels: learned = \"pin(P01)\"",
            )
        }
    }

    companion object {
        const val FILE = "book/timeline.toml"
        private const val RIGHT = 0

        fun read(
            toml: TomlSource,
            source: TitleSource,
            trees: List<SeasonTree>,
            directory: FileDeclarations?,
        ): Outcome<TimelineBook> {
            val page = BookPage(toml, FILE, ProblemCode.BIND_TIMELINE_INVALID)
            val sources = BookSources(trees, directory, SameWords(source))
            val book =
                TimelineReader(page, BookNames(page, source, trees), sources, BookCameras(source)).read().also {
                    it.unheard()
                }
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
