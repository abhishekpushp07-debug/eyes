package studio.script.compiler.lower

import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ThreadId
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.WatchCodes
import studio.script.compiler.check.WatchRow
import studio.script.compiler.check.opposite
import studio.script.model.ir.Op
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.DeviceNames
import studio.script.model.story.StoryLine
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable

/** What one episode takes from the file of watchers: its rules, and the words for the page of devices. */
internal class EpisodeWatch(
    val table: WatchTable,
    val names: DeviceNames,
) {
    fun into(
        episode: Int,
        tables: MadeTables,
    ) {
        tables.put(episode, WatchTable.TABLE, table)
        if (names.device.isNotEmpty()) tables.put(episode, DeviceNames.TABLE, names)
    }
}

/** The op at which a window opens or shuts. It counts only where it was played, that is in its [branch]. */
private class Border(
    val episode: Int,
    val pc: Int,
    val branch: Set<FlagExpr.Term> = emptySet(),
)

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
        val opens = episode == open.episode
        if (episode < open.episode || given == null) return null
        return WatchRule(
            row.id,
            row.reader,
            row.through,
            row.threads.filter(shown).sortedBy { it.value },
            row.way,
            if (opens) open.pc else BEFORE_EPISODE,
            shut?.pc?.takeIf { episode == shut.episode },
            if (opens) row.given else given.takeIf { it.isNotEmpty() }?.let(::FlagExpr),
            row.past,
        )
    }
}

/** Turns the rows into the tables of one season. An episode that no row touches is left out. */
internal class WatchLowering(
    private val input: SeasonInput,
) {
    private val episodes = input.episodes.associateBy { it.pack.header.episode }.toSortedMap()
    private val seasons =
        input.source.manifest.seasons
            .map { it.id }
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
        val first = input.tree.resolved.threads.first
        val rules =
            windows.mapNotNull { it.rule(number) { id -> first[id].let { it == null || it.episode <= number } } }
        val names = windows.mapNotNull { window -> window.row.name?.let { window.row.id to it } }.toMap()
        return EpisodeWatch(WatchTable(rules), DeviceNames(names.filterKeys { id -> rules.any { it.id == id } }))
    }

    /** Null when nothing of the row lies in this season. A border in another one is a border outside. */
    private fun window(row: WatchRow): Window? {
        val here = input.tree.season.id
        val opensLater = row.from != null && seasons.indexOf(row.from.season) > seasons.indexOf(here)
        val shutBefore = row.until != null && seasons.indexOf(row.until.season) < seasons.indexOf(here)
        if (opensLater || shutBefore) return null
        val open = row.from?.takeIf { it.season == here }?.let(::border) ?: Border(episodes.firstKey(), BEFORE_EPISODE)
        val shut = row.until?.takeIf { it.season == here }?.let(::border)
        val written =
            row.given
                ?.terms
                .orEmpty()
                .toSet()
        val carried = written + open.branch
        val last = shut?.episode ?: episodes.lastKey()
        if (last > open.episode && (open.branch - written).any { open.changes(it) }) refuse(row, "opens")
        lasting(row, open.branch - written, shut, carried)
        return Window(row, open, shut, carried, shut?.let { after(row, it, carried) })
    }

    /** A later season sees nothing of this one, so there a border in a branch would count for everybody. */
    private fun lasting(
        row: WatchRow,
        opens: Set<FlagExpr.Term>,
        shut: Border?,
        carried: Set<FlagExpr.Term>,
    ) {
        if (input.tree.season.id == seasons.last()) return
        if (row.until?.season != input.tree.season.id && opens.isNotEmpty()) refuse(row, "opens")
        if ((shut?.branch.orEmpty() - carried).isNotEmpty()) refuse(row, "shuts")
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

    private fun border(line: StoryLine): Border {
        val ops =
            episodes
                .getValue(line.episode)
                .pack.ops
        val block = ops.blocks()[line.pc]?.let { ops[it] as Op.JumpUnless }
        return Border(
            line.episode,
            line.pc,
            block
                ?.expr
                ?.terms
                .orEmpty()
                .toSet(),
        )
    }

    /** Can an answer after this place still set the flag? Then the condition would not mean the same later on. */
    private fun Border.changes(term: FlagExpr.Term): Boolean {
        val line =
            episodes
                .getValue(episode)
                .sources.refs[pc]
                .line
        return input.tree.flags.flags[term.flag]
            .orEmpty()
            .any { it.episode > episode || (it.episode == episode && it.ref.line > line) }
    }

    private fun refuse(
        row: WatchRow,
        verb: String,
    ) {
        val message =
            "This window $verb inside a branch, and a later episode cannot see which one was taken. Say it with 'given'"
        problems.add(invalid(row.ref, message, WatchCodes.ROW))
    }

    private companion object {
        const val ONE = 1
    }
}
