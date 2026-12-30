package studio.engine.sitting

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.vm.choiceDirection
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.option
import studio.script.model.story.question

/** A move in the numbers the machine counts with. The writer names lines and the first words of an option. */
internal class PlayedMove(
    written: Sitting.Move,
    val ask: Int,
    val strikes: List<Int>,
    val silent: List<Int>,
    val answers: List<Reply>,
) {
    /** Where it is asked. */
    val pc: Int = written.at.pc
    val kind: Sitting.MoveKind = written.kind
    val voices: Int = written.voices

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
            move,
            ask,
            move.strikes.mapNotNull(question::option),
            move.silent.mapNotNull(question::option),
            move.answers.mapNotNull { row ->
                question.option(row.option)?.let { PlayedMove.Reply(it, row.by, row.item) }
            },
        )
    }

/** The option that is taken when the time of this question runs out. */
internal fun EpisodePack.silence(ask: Int): Int? = (choiceDirection(ask)?.get("onTimeout") as? JsonPrimitive)?.intOrNull
