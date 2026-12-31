package studio.script.compiler.check

import studio.kernel.FlagId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.EndingTable
import studio.script.model.story.Sittings
import studio.script.model.story.Sittings.Sitting
import studio.script.model.story.option

/** What a hearing shows him: its outcome when it closes, and its record as soon as he has answered. */
internal fun SeasonInput.hearings(): List<FlagReader> =
    episodes.flatMap { episode ->
        val room =
            episode.tables
                .of(Sittings.TABLE)
                ?.value
                .orEmpty()
        room.flatMap { (id, sitting) -> outcomes(id, sitting, episode.pack) + episode.pack.record(id, sitting) }
    }

/** The outcome is chosen when the hearing closes, and it never turns. */
private fun SeasonInput.outcomes(
    id: String,
    sitting: Sitting,
    pack: EpisodePack,
): List<FlagReader> {
    val flags: Set<FlagId> = sitting.degrees.flatMap { it.whenever?.flags.orEmpty() }.toSet()
    return pack.closings(sitting).map { pc ->
        val from = here(sitting.until.copy(pc = pc))
        FlagReader("chooses the outcome of the hearing \"$id\"", flags, from = from, once = true)
    }
}

/** Whoever walks past a branch has left the room all the same. So a last line inside one closes it behind the branch too. */
private fun EpisodePack.closings(sitting: Sitting): List<Int> {
    val last = sitting.until.pc
    val jump = ops.take(last).indexOfLast { it is Op.JumpUnless }
    val behind = (ops.getOrNull(jump) as? Op.JumpUnless)?.to ?: return listOf(last)
    val inside = behind > last && sitting.from.pc < jump
    return if (inside) listOf(last, behind) else listOf(last)
}

/** A line is struck, or the other side puts something in, after one option and not after another. */
private fun EpisodePack.record(
    id: String,
    sitting: Sitting,
): List<FlagReader> =
    sitting.moves.mapNotNull { move ->
        val ask = (ops.getOrNull(move.at.pc) as? Op.Ask)?.interaction ?: return@mapNotNull null
        val question = interactions[ask]
        val marks =
            question.options.indices.map { option ->
                val struck = move.strikes.any { question.option(it) == option }
                struck to move.answers.filter { question.option(it.option) == option }.map { it.by to it.item }
            }
        val answer = EndingTable.Settled(header.episode, ask, ANY)
        FlagReader("changes the record of the hearing \"$id\"", emptySet(), setOf(answer))
            .takeIf { marks.distinct().size > ALIKE }
    }

private const val ANY = 0
private const val ALIKE = 1
