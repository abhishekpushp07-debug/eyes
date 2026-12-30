package studio.script.compiler.check

import studio.kernel.AssetId
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.story.lockRows
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.LockDef
import studio.script.model.story.LockDef.Door

/**
 * An old conversation is read in a file that holds it, and nowhere else. The phone takes a line of it while exactly one such
 * file is open: with two it cannot tell in which of them he means it. Whoever wants all of it has it with any of them.
 */
internal class OldChats(
    private val input: SeasonInput,
    private val declared: FileDeclarations?,
    /** What opens a file. Null: it is there from the start. */
    private val opens: (AssetId) -> Thing?,
) {
    private val known = mutableMapOf<Pair<Spot, Target>, List<List<Thing>>>()

    /** Any line of the old conversation in which this stands, or all of it. Null: it stands in none. */
    fun of(target: Target): Target? =
        target.chat()?.takeIf { input.tree.opening(target, declared) != null }?.let { chat ->
            if (target is Target.Thread) target else Target.Message(chat, "")
        }

    /** The ways to have [old] in his hands at the question [at], each with all it needs. */
    fun ways(
        at: Spot,
        old: Target,
    ): List<List<Thing>> =
        known.getOrPut(at to old) {
            val files = input.tree.opening(old, declared).orEmpty()
            if (files.isEmpty()) return@getOrPut never("$NOWHERE = \"${old.chat()}\"")
            if (old is Target.Thread) return@getOrPut files.map { listOfNotNull(opens(it)?.holding(it, at)) }
            val second = files.associateWith { second(it, at) }
            files
                .filter { one -> (files - one).all { second[it] != null } }
                .map { one ->
                    listOfNotNull(opens(one)?.holding(one, at)) +
                        (files - one).flatMap { second[it].orEmpty() }
                }.ifEmpty { never(TWICE) }
        }

    private fun never(comes: String) = listOf(listOf(Thing("the old chat", emptySet(), comes)))

    private fun Thing.holding(
        file: AssetId,
        at: Spot,
    ) = Thing("the old chat in the file $file" + from.lines(" of ", at), from, comes)

    /** Nothing when this file cannot be open too by then. Null when it lies open from the start. */
    private fun second(
        file: AssetId,
        at: Spot,
    ): List<Thing>? {
        val lock = lock(file)
        val gate = opens(file)?.from
        val from =
            when {
                lock.isEmpty() -> gate ?: return null
                gate == null || gate.any { it.isBefore(lock.first()) } -> lock
                else -> gate
            }.filterTo(mutableSetOf()) { it.isBefore(at) }
        if (from.isEmpty()) return emptyList()
        val (given, passed) = from.partition { it.option != null }.toList().map { it.toSet() }
        val beside = "as well" + given.lines(" with the right answer to ", at) + BESIDE
        return listOf(Thing("the file $file" + passed.lines(" of ", at), from, beside, absent = true))
    }

    /** The right answers to the lock before the folder of this file. */
    private fun lock(file: AssetId): Set<Spot> {
        val folder =
            declared
                ?.byId
                ?.get(file)
                ?.details
                ?.folder ?: return emptySet()
        return input.episodes
            .flatMapIndexed { index, episode ->
                val lock = episode.locks().firstOrNull { it.before == Door.Folder(folder) }
                lock?.let { episode.right(index, it.ask) }.orEmpty()
            }.toSet()
    }

    private fun LoweredEpisode.locks(): List<LockDef> =
        tables
            .of(lockRows)
            ?.value
            ?.locks
            .orEmpty()

    private fun Spot.isBefore(at: Spot) = episode < at.episode || (episode == at.episode && pc < at.pc)

    /** Where the writer finds them. A line of another evening is named with it. */
    private fun Set<Spot>.lines(
        how: String,
        at: Spot,
    ): String {
        val places =
            map { spot ->
                val there = input.episodes[spot.episode]
                val line = "line ${there.sources.refs[spot.pc].line}"
                if (spot.episode == at.episode) line else "e${there.pack.header.episode} $line"
            }.distinct()
        return if (places.isEmpty()) "" else how + places.joinToString()
    }

    private companion object {
        const val NOWHERE = "in no file, so nobody can open it: files.toml wants a [[file]] with thread"
        const val TWICE = "in two files that are always open, and then nobody can hand in a line of it"
        const val BESIDE = ", and nobody can hand in a line of an old chat in two open files"
    }
}

/** The right answers to the question at line [pc] of this episode, the [index]th of the season. */
internal fun LoweredEpisode.right(
    index: Int,
    pc: Int,
): Set<Spot> {
    val options = (pack.ops[pc] as? Op.Ask)?.let { pack.interactions[it.interaction].options }.orEmpty()
    return options.indices.filter { options[it].result == ChoiceResult.RIGHT }.mapTo(
        mutableSetOf(),
    ) { Spot(index, pc, it) }
}
