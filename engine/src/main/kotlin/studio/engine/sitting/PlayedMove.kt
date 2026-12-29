package studio.engine.sitting

import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.option
import studio.script.model.story.question

/** A move in the numbers the machine counts with. The writer names lines and the first words of an option. */
internal class PlayedMove(
    val ask: Int,
    val kind: Sitting.MoveKind,
    val voices: Int,
    val strikes: List<Int>,
    val answers: List<Reply>,
) {
    /** What the other side puts in after [option]. */
    class Reply(
        val option: Int,
        val by: ContactId,
        val item: Target,
    )
}

/** Worked out once for a pack. What the check of the title would have refused is left out and never played. */
internal fun EpisodePack.played(sitting: Sitting): List<PlayedMove> =
    sitting.moves.mapNotNull { move ->
        val ask = question(move) ?: return@mapNotNull null
        val question = interactions[ask]
        PlayedMove(
            ask,
            move.kind,
            move.voices,
            move.strikes.mapNotNull(question::option),
            move.answers.mapNotNull { row ->
                question.option(row.option)?.let { PlayedMove.Reply(it, row.by, row.item) }
            },
        )
    }
