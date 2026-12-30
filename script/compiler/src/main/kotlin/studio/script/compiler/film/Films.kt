package studio.script.compiler.film

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SpanTarget
import studio.script.model.story.FilmTable
import studio.script.model.story.WallTable

/** Phase 54's line in the lists of the season. */
internal object Films {
    fun check(input: SeasonInput): List<Problem> = input.moving().flatMap { it.problems() }

    fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        for (episode in input.moving()) {
            episode.films?.let { into.put(episode.number, FilmTable.TABLE, it.table) }
            episode.walls?.let { into.put(episode.number, WallTable.TABLE, it.table) }
        }
    }

    private fun SeasonInput.moving(): List<MovingPictures> {
        val shelf = FilmShelf(source.titleDir)
        val arrival = FilmArrival(this)
        val clocks = ToldClocks(this, arrival)
        val choices = tree.episodes.associate { it.number to it.bindings.overrides.choices }
        return episodes.map { MovingPictures(it, shelf, choices[it.pack.header.episode].orEmpty(), arrival, clocks) }
    }
}

/** The films and the walls of one episode, and the questions about them. */
private class MovingPictures(
    private val episode: LoweredEpisode,
    shelf: FilmShelf,
    private val choices: Map<SourceRef, InteractionBinding>,
    private val arrival: FilmArrival,
    clocks: ToldClocks,
) {
    val number = episode.pack.header.episode
    val films =
        episode.tables
            .of(FilmRows.TABLE)
            ?.takeIf { it.value.film.isNotEmpty() }
            ?.let { FilmBinding(episode, it, shelf) }
    private val shown = films?.table ?: FilmTable()
    private val rowless = RowlessFilms(episode, shelf)
    val walls =
        episode.tables
            .of(WallRows.TABLE)
            ?.takeIf { it.value.wall.isNotEmpty() }
            ?.let { rows -> WallBinding(rows, shown) { words, at, wall -> clocks.find(words, at, episode, wall) } }

    /** The packs hold the plans when the season is checked, and not yet while its tables are made. */
    private fun plans(): List<Problem> =
        episode.tables
            .of(WallRows.TABLE)
            ?.let(WallPlans(episode)::problems)
            .orEmpty()

    /** A table that does not hold would accuse answers that are right, so the questions wait for it. */
    fun problems(): List<Problem> =
        (films?.problems().orEmpty() + walls?.problems().orEmpty() + plans()).ifEmpty { questions() }

    private fun questions(): List<Problem> {
        val fair = FairAnswer(shown, walls?.table ?: WallTable())
        return episode.pack.ops.withIndex().flatMap { (pc, op) ->
            val options =
                (op as? Op.Ask)
                    ?.let { episode.pack.interactions[it.interaction] }
                    ?.options
                    .orEmpty()
            val line = episode.sources.refs[pc]
            val ref = choices[line]?.block?.ref ?: line
            val soon = episode.opens(pc)?.let { opened -> arrival.fault(opened, episode, pc)?.to(opened.code) }
            // On the timeline both ends of a silence rest on what was seen. Only on a wall is one drawn by hand.
            val drawn = options.takeIf { episode.opens(pc) != null } ?: options.filterNot(OptionDef::isSilence)
            val unfair = fair.of(drawn).map { (option, fault) -> "option '${option.label}': $fault" to fault.code }
            val frames = rowless.faults(options).map { it to ProblemCode.BIND_CLIP_INVALID }
            (unfair + frames + listOfNotNull(soon)).map { (told, code) -> invalid(ref, told, code) }
        }
    }
}

private fun OptionDef.isSilence(): Boolean = targets.any { it is SpanTarget }
