package studio.script.compiler.film

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Written
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedCamera
import studio.script.model.story.FeedExit
import studio.script.model.story.FeedFilm
import studio.script.model.story.FeedRecord
import studio.script.model.story.FilmTable
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpan
import studio.script.model.story.WallSpec
import studio.script.model.story.WallTable

private const val EARLIER = -1
private const val SECOND_MS = 1_000L
private const val MINUTE_MS = 60_000L
private const val MINUTE_S = 60
private const val DAY_S = 86_400
private const val HALF_DAY_S = DAY_S / 2

/**
 * The camera walls of one episode, their times counted in milliseconds from the start of each. [tells] finds the
 * operation whose words say that a clock is wrong, for a wall that comes with another.
 */
internal class WallBinding(
    private val written: Written<WallRows>,
    private val films: FilmTable,
    private val tells: (words: String, at: SourceRef, wall: Int) -> Outcome<ToldClock>,
) {
    private val rows = written.value.wall
    private val told =
        rows
            .flatMapIndexed { index, wall ->
                wall.cameras.mapIndexedNotNull { place, camera ->
                    val at = written.at("wall[$index].cameras[$place].known")
                    camera.known?.let { (wall.id to camera.id) to tells(it, at, wall.item()) }
                }
            }.toMap()

    val table = WallTable(rows.map(::wall))

    /** Without the line that tells of a clock nobody knows how the wall opens. */
    fun problems(): List<Problem> = told.values.flatMap { it.problemsOrEmpty() }.ifEmpty { faults() }

    private fun faults(): List<Problem> =
        table.walls.flatMapIndexed { index, wall ->
            val broken = wall.faults(films).map { fault -> place(index, fault) to fault }
            val unfair = if (broken.isEmpty()) wall.unfair(films).map { "wall[$index].id" to "$it" } else emptyList()
            (broken + unfair).map { (path, fault) -> problem(path, "wall '${wall.id}': $fault") }
        }

    /** A fault of one camera stands at that camera. */
    private fun place(
        index: Int,
        fault: String,
    ): String {
        val camera = rows[index].cameras.indexOfFirst { fault.startsWith("camera '${it.id}':") }
        return if (camera in rows[index].cameras.indices) "wall[$index].cameras[$camera].id" else "wall[$index].id"
    }

    private fun problem(
        path: String,
        message: String,
    ): Problem = invalid(written.at(path), message, ProblemCode.BIND_WALL_INVALID)

    private fun wall(row: WallRow): WallSpec =
        WallSpec(
            row.id,
            row.item(),
            WallSpan(row.starts, row.minutes * MINUTE_MS),
            row.cameras.map { feed(it, row.starts.clock.minuteOfDay * MINUTE_S, told[row.id to it.id]?.getOrNull()) },
            row.plan,
        )

    private fun feed(
        row: CameraRow,
        start: Int,
        told: ToldClock?,
    ): WallFeed {
        fun ms(second: Int): Long = since(start, second) * SECOND_MS
        val later = (told as? ToldClock.At)?.pc
        return WallFeed(
            row.id,
            row.label,
            FeedCamera(row.quiet, row.fast * SECOND_MS, told == ToldClock.Before, row.mark, later),
            FeedRecord(
                row.films.map { FeedFilm(it.film, ms(it.at)) },
                row.dark.map { DarkSpan(ms(it.from), ms(it.to), it.text) },
            ),
            row.exits.map { FeedExit(it.id, it.label, it.coords, it.to) },
        )
    }

    private fun WallRow.item(): Int = at?.pc ?: EARLIER

    /** The nearer of the two ways round the clock, so that a wall can cross midnight and a film can lie before its start. */
    private fun since(
        start: Int,
        second: Int,
    ): Int = Math.floorMod(second - start + HALF_DAY_S, DAY_S) - HALF_DAY_S
}

internal fun LoweredEpisode.walls(): List<WallRow> =
    tables
        .of(WallRows.TABLE)
        ?.value
        ?.wall
        .orEmpty()

/** The empty view of every camera and the films it recorded. */
internal fun WallRow.files(): List<AssetId> = cameras.map { it.quiet } + cameras.flatMap { it.films }.map { it.film }
