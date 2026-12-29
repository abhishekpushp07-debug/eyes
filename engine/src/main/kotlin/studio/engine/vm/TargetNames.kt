package studio.engine.vm

import studio.engine.world.Answered
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target
import studio.script.model.ir.withParts

// What a save calls a declared thing. Its place would move with an update that puts another one in front, and the words of
// a message change with every mended letter. So a message is called by its row, and only by a row that he had by then.

/** [before] is the first row that was not there yet when he answered. */
internal fun World.code(
    thing: Target,
    before: Int = nextSeq,
): Int = byRow(thing, before).address.hashCode()

/** The thing that a number in the last answer stands for. Null when the script no longer has it. */
internal fun World.declared(
    pack: EpisodePack,
    interaction: Int,
    number: Target.Pick,
): Target? = declared(pack.interactions[interaction], number, pending.attempt(interaction).answers.lastOrNull())

/** The same for any answer to the question. */
internal fun World.declared(
    question: InteractionDef,
    number: Target.Pick,
    answer: Answered?,
): Target? {
    val option = number.option ?: return question.declared(number)
    val before = answer?.seq ?: nextSeq
    val things =
        question.options
            .getOrNull(option)
            ?.targets
            .orEmpty()
    return things.firstOrNull { code(it, before) == number.index }
}

/** The grounds that a kept table stood on, while the script still has them. */
internal fun World.grounds(
    pack: EpisodePack,
    interaction: Int,
    table: Target,
): Target? =
    table
        .table()
        ?.items
        ?.firstNotNullOfOrNull { it as? Target.Pick }
        ?.let { declared(pack, interaction, it) }

private fun World.byRow(
    thing: Target,
    before: Int,
): Target {
    if (thing !is Target.Message) return thing.withParts { byRow(it, before) } ?: thing
    val rows = threads[thing.thread]?.items.orEmpty().takeWhile { it.seq < before }
    return rows.bubblesOf(thing).firstOrNull()?.let { rowIn(thing.thread, it.seq) } ?: thing
}
