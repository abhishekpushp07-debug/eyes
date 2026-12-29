package studio.script.compiler.lower

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ThreadId
import studio.script.compiler.bind.SeasonPoint
import studio.script.compiler.bind.WatchRow
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.WatchCodes
import studio.script.compiler.check.opposite
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Op
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable

/** What one episode takes from the file of watchers: its rules, and the words for the page of devices. */
internal class EpisodeWatch(
    val table: WatchTable,
    val direction: Map<String, JsonObject>,
)

/** The op at which a window opens or shuts. It counts only where it was played, that is in its [branch]. */
private class Border(
    val point: SeasonPoint,
    val pc: Int,
    val branch: List<FlagExpr.Term>,
) {
    /** The last episode in which something lies before this border. */
    val episode: Int get() = if (point.line == null) point.episode.dec() else point.episode
}

/**
 * A row between its borders. An episode cannot see which branch an earlier one took, so there the condition says it:
 * [carried] after the window opened, [after] when it shut in one branch only. Null when it shut for everybody.
 */
private class Window(
    val row: WatchRow,
    private val open: Border,
    private val shut: Border?,
    private val carried: Set<FlagExpr.Term>,
    private val after: Set<FlagExpr.Term>?,
) {
    fun rule(
        episode: Int,
        shown: (ThreadId) -> Boolean,
    ): WatchRule? {
        val given = if (shut != null && episode > shut.episode) after else carried
        val opens = episode == open.point.episode
        if (episode < open.point.episode || given == null) return null
        return with(row.rule) {
            WatchRule(
                id,
                reader,
                through,
                threads.filter(shown).sortedBy { it.value },
                way,
                if (opens) open.pc else BEFORE_EPISODE,
                shut?.pc?.takeIf { episode == shut.point.episode },
                if (opens) this.given else given.takeIf { it.isNotEmpty() }?.let(::FlagExpr),
                past,
            )
        }
    }
}

/** Turns the rows of the season into ops. An episode that no row touches is left out. */
internal class WatchLowering(
    private val season: SeasonTree,
    episodes: List<LoweredEpisode>,
) {
    private val episodes = episodes.associateBy { it.pack.header.episode }.toSortedMap()
    private val problems = mutableListOf<Problem>()

    fun lower(rows: List<WatchRow>): Outcome<Map<Int, EpisodeWatch>> {
        val windows = rows.mapNotNull(::window)
        if (problems.isNotEmpty()) return Outcome.Err(problems.toList())
        val all = episodes.keys.associateWith { episode(it, windows) }
        return Outcome.Ok(all.filterValues { it.table.rules.isNotEmpty() })
    }

    private fun episode(
        number: Int,
        windows: List<Window>,
    ): EpisodeWatch {
        // A conversation that the season has not opened yet is not named in this pack.
        val first = season.resolved.threads.first
        val rules =
            windows.mapNotNull { window ->
                window.rule(number) { id -> first[id].let { it == null || it.episode <= number } }?.let {
                    window.row to
                        it
                }
            }
        val words =
            rules.filter { (row) -> row.label.isNotEmpty() }.associate { (row, rule) ->
                "watch.${rule.id}" to JsonObject(row.label.mapValues { JsonPrimitive(it.value) })
            }
        return EpisodeWatch(WatchTable(rules.map { it.second }), words)
    }

    private fun window(row: WatchRow): Window? {
        val open = border(row, row.from) ?: return null
        val shut = row.until?.let { border(row, it) ?: return null }
        val written =
            row.rule.given
                ?.terms
                .orEmpty()
                .toSet()
        val carried = written + open.branch
        val last = shut?.episode ?: episodes.lastKey()
        if (last > open.point.episode && (open.branch - written).any { open.changes(it) }) refuse(row, "opens")
        return Window(row, open, shut, carried, shut?.let { after(row, it, carried) })
    }

    /** What still holds after a window that shut in one branch only. Null when it is shut in every world. */
    private fun after(
        row: WatchRow,
        shut: Border,
        carried: Set<FlagExpr.Term>,
    ): Set<FlagExpr.Term>? {
        if (shut.branch.isEmpty() || shut.episode == episodes.lastKey()) return null
        // Once the flag stands that the condition forbids, the window is shut already and stays so.
        if (shut.branch.any { !it.negated && it.opposite() in carried }) return carried
        val left = shut.branch - carried
        if (left.size > ONE || left.any { shut.changes(it) }) refuse(row, "shuts")
        return left.firstOrNull()?.let { carried + it.opposite() }
    }

    private fun border(
        row: WatchRow,
        point: SeasonPoint,
    ): Border? {
        val lowered = episodes[point.episode] ?: return null
        if (point.line == null) return Border(point, FIRST_OP, emptyList())
        val ops = lowered.pack.ops
        val pc =
            lowered.sources.refs.indices.firstOrNull {
                lowered.sources.refs[it] == point.line &&
                    ops[it] !is Op.Enter
            }
        if (pc !=
            null
        ) {
            return Border(point, pc, ops.blocks()[pc]?.let { (ops[it] as Op.JumpUnless).expr.terms }.orEmpty())
        }
        problems.add(
            invalid(row.ref, "Line ${point.line.line} is never played, so nothing can begin or end there", CODE),
        )
        return null
    }

    /** Can an answer after this place still set the flag? Then the condition would not mean the same later on. */
    private fun Border.changes(term: FlagExpr.Term): Boolean =
        season.flags.flags[term.flag]
            .orEmpty()
            .any { SeasonPoint(it.episode, it.ref) > point }

    private fun refuse(
        row: WatchRow,
        verb: String,
    ) {
        val message =
            "This window $verb inside a branch, and a later episode cannot see which one was taken. Say it with 'given'"
        problems.add(invalid(row.ref, message, CODE))
    }

    private companion object {
        const val FIRST_OP = 0
        const val ONE = 1
        val CODE = WatchCodes.ROW
    }
}
