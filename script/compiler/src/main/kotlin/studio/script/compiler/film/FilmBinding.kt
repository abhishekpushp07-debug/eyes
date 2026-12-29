package studio.script.compiler.film

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.assets.FilmKind
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Written
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmThing
import studio.script.model.story.FilmWords
import studio.script.model.story.HeardLine
import studio.script.model.story.MomentMark
import studio.script.model.story.ThingPlace

private const val ONE = 1
private const val WIDE = 640
private const val HIGH = 360

/** The films of one episode in frames, held against their files. A film nobody has made yet keeps the numbers of its row. */
internal class FilmBinding(
    private val episode: LoweredEpisode,
    private val written: Written<FilmRows>,
    shelf: FilmShelf,
) {
    private val rows = written.value.film
    private val files = rows.associate { it.id to shelf.files(it) }

    val table = FilmTable(rows.map(::film), rows.firstOrNull { it.opening }?.id)

    fun problems(): List<Problem> =
        rows.flatMap { row ->
            (file(row) + outside(row) + giveaways(row)).map { problem(row, "film '${row.id}': $it") }
        } +
            whole()

    /** What the finished table says of itself comes last: a second outside the film has its own words already. */
    private fun whole(): List<Problem> {
        val opening = rows.filter { it.opening }
        val twice = opening.drop(ONE).map { problem(it, "an episode has one opening film") }
        return twice +
            table.faults().map { fault ->
                val row = rows.firstOrNull { fault.startsWith("film '${it.id}':") } ?: opening.firstOrNull()
                problem(row ?: rows.first(), fault)
            }
    }

    private fun problem(
        row: FilmRow,
        message: String,
    ): Problem = invalid(written.at("film[${rows.indexOf(row)}].id"), message, ProblemCode.BIND_CLIP_INVALID)

    private fun film(row: FilmRow): FilmDef {
        val clock = row.size.clock

        fun frame(second: Double) = clock.frame(second) ?: clock.frames.dec()
        val picture = files.getValue(row.id).header?.picture
        return FilmDef(
            row.id,
            FilmSize(clock.frames, clock.fps, picture?.width ?: WIDE, picture?.height ?: HIGH),
            FilmStills(row.poster, row.strip),
            FilmWords(
                row.seen.map { MomentMark(frame(it.from), frame(it.to), it.text, it.still) },
                row.heard.map { HeardLine(frame(it.from), frame(it.to), it.text, it.who) },
            ),
            row.things.map { thing ->
                FilmThing(thing.id, thing.label, thing.path.map { ThingPlace(frame(it.at), it.coords) })
            },
        )
    }

    /** A row that does not say what its file holds would put every answer into another frame. */
    private fun file(row: FilmRow): List<String> {
        val own = files.getValue(row.id)
        val said = row.size.run { "$frames frames at $fps" }
        val found = own.header?.time?.run { "$frames frames at $fps" } ?: said
        val lie = "the row says $said a second, the file has $found".takeIf { found != said }
        return own.faults(if (row.opening) FilmKind.OPENING else FilmKind.CLIP) +
            listOfNotNull(lie, own.strip(row.strip))
    }

    private fun outside(row: FilmRow): List<String> {
        val clock = row.size.clock
        val seen = row.seen.flatMap { listOf(it.from, it.to) }
        val heard = row.heard.flatMap { listOf(it.from, it.to) }
        val places = row.things.flatMap { thing -> thing.path.map { it.at } }
        return (seen + heard + places).filter { clock.frame(it) == null }.map { "second $it lies outside the film" }
    }

    /**
     * Words say what is to be seen. If they said what it proves, only somebody who cannot see it would be told. What is
     * heard is written down as it is said, answer or not: whoever hears it hears the same.
     */
    private fun giveaways(row: FilmRow): List<String> {
        val answers = answers(row.id).map { it to Fold.tokens(it) }.filter { it.second.isNotEmpty() }
        return row.seen.map { it.text }.flatMap { text ->
            val words = Fold.tokens(text)
            answers.filter { words.containsAll(it.second) }.map { "\"$text\" gives away \"${it.first}\"" }
        }
    }

    /** The labels of the right options of every question that opens this film. */
    private fun answers(film: AssetId): List<String> =
        episode.pack.ops
            .filterIndexed { pc, _ -> film.value in opens(pc) }
            .filterIsInstance<Op.Ask>()
            .flatMap { episode.pack.interactions[it.interaction].options }
            .filter { it.result == ChoiceResult.RIGHT }
            .map { it.label }

    private fun opens(pc: Int): List<String> {
        val name = episode.pack.direction["choice.$pc"]?.get("artifact") as? JsonPrimitive
        return FilmArtifact.of(name?.content)?.ids.orEmpty()
    }
}

/** Phase 54's line in the lists of the season. */
internal object Films {
    fun check(input: SeasonInput): List<Problem> = input.films().flatMap { (_, films) -> films.problems() }

    fun make(
        input: SeasonInput,
        into: MadeTables,
    ) = input.films().forEach { (episode, films) -> into.put(episode, FilmTable.TABLE, films.table) }

    private fun SeasonInput.films(): List<Pair<Int, FilmBinding>> {
        val shelf = FilmShelf(source.titleDir)
        return episodes.mapNotNull { episode ->
            val rows = episode.tables.of(FilmRows.TABLE)?.takeIf { it.value.film.isNotEmpty() }
            rows?.let { episode.pack.header.episode to FilmBinding(episode, it, shelf) }
        }
    }
}
