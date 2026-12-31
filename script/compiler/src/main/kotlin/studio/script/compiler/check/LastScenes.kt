package studio.script.compiler.check

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.EndingBook
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.CaseTable
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Ending

/** A branch of the last evening that only the roads to [ending] show, from [first] to [last]. */
internal class LastScene(
    private val evening: LoweredEpisode,
    val ending: Ending,
    val first: Int,
    val last: Int,
) {
    private val rows get() = (first..last).filter { evening.pack.ops[it] !is Op.Enter }
    val ref: SourceRef get() = evening.sources.refs[first]
    val enters: Fact.Passed get() = Fact.Passed(evening.pack.header.episode, first)
    val length: Int get() = rows.size

    /** The words that he reads last on such a road. */
    val words: String? get() = rows.mapNotNull { evening.pack.ops[it].shown() }.lastOrNull()

    /** Where it stands. A branch that does not say so goes on where the evening was. */
    val place: String get() =
        when (
            val at =
                evening.pack.ops
                    .take(last.inc())
                    .filterIsInstance<Op.Enter>()
                    .lastOrNull()
                    ?.context
        ) {
            is OpContext.InThread -> at.id.value
            is OpContext.InApp -> at.id.value
            else -> "scene"
        }

    /** All that he reads or may say there, row by row. */
    val texts: List<Pair<SourceRef, List<String>>> get() =
        rows.map { evening.sources.refs[it] to evening.pack.texts(evening.pack.ops[it]) }

    /** The pins that he gets there. */
    val pins: Map<PinId, SourceRef> get() =
        rows
            .mapNotNull { row ->
                (evening.pack.ops[row] as? Op.Grant)?.let { it.pin to evening.sources.refs[row] }
            }.toMap()

    /** The rows at which he could fail, or has to have something in his hand. Here he only looks, or says one thing. */
    fun traps(): List<SourceRef> =
        rows
            .filter { row ->
                when (val op = evening.pack.ops[row]) {
                    is Op.Ask -> {
                        evening.pack.interactions[op.interaction].isTrap()
                    }

                    is Op.Page -> {
                        evening.pack.pages[op.page]
                            .lines
                            .any { line -> line.any { it is PagePart.Blank } }
                    }

                    else -> {
                        false
                    }
                }
            }.map { evening.sources.refs[it] }
}

/**
 * What the last evening shows on the roads to one end and on no other. An end without such a scene is only a name.
 * [bare] holds one road for each ending on which nothing of the kind comes.
 */
internal class LastScenes private constructor(
    val scenes: List<LastScene>,
    val bare: Map<Ending, Road>,
) {
    companion object {
        /**
         * Every branch is walked beside the table alone. All that a long last evening remembers, taken together, is soon
         * more than the walk can hold. What is still too much is told.
         */
        fun of(
            input: SeasonInput,
            table: EndingTable,
        ): Outcome<LastScenes> {
            val evening = input.episodes.single { it.pack.header.episode == table.after }
            val scenes =
                evening.blocks().mapNotNull { block ->
                    val enters = evening.enters(block)
                    val ends = input.ends(table, listOf(enters)).orElse { return it }
                    val seen = ends.filterValues { some -> some.any { enters in it.facts } }.keys
                    seen.singleOrNull()?.let { LastScene(evening, it, block.first, block.last) }
                }
            val bare =
                table.endings.mapNotNull { ending ->
                    val own = scenes.filter { it.ending == ending }.map { it.enters }
                    val roads = input.ends(table, own).orElse { return it }[ending].orEmpty()
                    val without = roads.filter { road -> own.none { it in road.facts } }
                    without.minByOrNull { it.turns.size }?.let { ending to it }
                }
            return Outcome.Ok(LastScenes(scenes, bare.toMap()))
        }
    }
}

private inline fun <T> Outcome<T>.orElse(leave: (Outcome.Err) -> Nothing): T =
    when (this) {
        is Outcome.Ok -> value
        is Outcome.Err -> leave(this)
    }

/** The roads to each ending. Those with none or two are told by the proof. */
private fun SeasonInput.ends(
    table: EndingTable,
    scenes: List<Fact>,
): Outcome<Map<Ending?, List<Road>>> {
    val season = episodes.map { it.pack }.filter { it.header.episode <= table.after }
    return Roads.of(season, table.watched() + scenes, source.player).map { roads ->
        roads.end.groupBy { table.matching(it.flags(), it.settled()).singleOrNull() }
    }
}

private fun LoweredEpisode.enters(block: IntRange) = Fact.Passed(pack.header.episode, block.first)

/** The branches of an evening. They never stand inside each other. */
private fun LoweredEpisode.blocks(): List<IntRange> =
    pack.ops.withIndex().mapNotNull { (index, op) -> (op as? Op.JumpUnless)?.let { index.inc() until it.to } }

/** An ending needs a scene of its own that he cannot fail, about what he has, and two endings close with different words. */
internal fun lastSceneProblems(
    input: SeasonInput,
    table: EndingTable,
): List<Problem> {
    val book = checkNotNull(input.books.of(EndingBook.TABLE))
    val found =
        LastScenes.of(input, table).orElse { none ->
            return none.problems.map { invalid(book.at("ending"), "${it.message} $UNSEEN") }
        }
    val words = RoadWords(input.episodes)
    val bare =
        found.bare.map { (ending, road) ->
            val message = "\"${ending.name}\" is only a name here: the last evening shows nothing of its own."
            invalid(book.at("ending[${table.endings.indexOf(ending)}].when"), message + words.example(road))
        }
    val traps =
        found.scenes.flatMap { scene ->
            val message =
                "He can get this wrong, and it is the last scene of \"${scene.ending.name}\". " +
                    "Let him only look, or say one thing"
            scene.traps().map { invalid(it, message) }
        }
    val things = LastThings(input, table.after)
    return bare + traps + found.scenes.flatMap(things::problems) + found.scenes.twins()
}

private fun List<LastScene>.twins(): List<Problem> =
    filter { it.words != null }.groupBy { it.words }.values.mapNotNull { same ->
        val ends = same.map { it.ending.name }.distinct()
        val message = "${ends.joinToString(" and ") { "\"$it\"" }} close with the same words"
        if (ends.size == ONE) null else invalid(same.last().ref, message).copy(severity = Severity.WARNING)
    }

private fun EpisodePack.texts(op: Op): List<String> =
    when (op) {
        is Op.Say -> {
            listOf(op.body.printed())
        }

        is Op.Ask -> {
            val ask = interactions[op.interaction]
            ask.options.flatMap { option -> listOf(option.label) + option.outcome.flatMap { texts(it) } } + ask.prompt
        }

        is Op.Sys -> {
            WORDS.mapNotNull { op.event.fields[it] }
        }

        else -> {
            op.beats()
        }
    }

private fun InteractionDef.isTrap(): Boolean =
    resolve !in HARMLESS || present == Presentation.PROOF || isSearch() ||
        options.any { it.result == ChoiceResult.WRONG }

/** An action has no buttons: he has to find what to touch. One that he may leave alone holds nobody up. */
private fun InteractionDef.isSearch(): Boolean =
    when (present) {
        Presentation.TOOL -> tool !in OPEN
        Presentation.ACTION -> resolve != Resolution.OPTIONAL
        else -> false
    }

private fun Op.shown(): String? = (this as? Op.Say)?.body?.printed() ?: beats().lastOrNull()

/** What the phone shows of an event. The other fields say who and of which kind. */
private val WORDS = listOf("label", "text", "body", "desc")
private val HARMLESS = setOf(Resolution.COMMIT, Resolution.OPTIONAL)

/** In these tools every touch is one of the options. In any other he has to find something, and may miss it. */
private val OPEN = setOf(Channels.TOOL, CaseTable.ENVELOPE, "devices", "field", "objection", "plea")
private const val UNSEEN =
    "Nobody can say whether every ending has a last scene. Let fewer flags decide what the last evening shows"
private const val ONE = 1
