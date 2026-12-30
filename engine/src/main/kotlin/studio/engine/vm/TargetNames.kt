package studio.engine.vm

import studio.engine.world.Answered
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Target
import studio.script.model.ir.withParts

// What a save calls a declared thing. Its place would move with an update that puts another one in front, and the words of
// a message change with every mended letter. So a message is called by its row, and only by a row that he had by then.

/** The number under which [thing] is kept, and of a message the row that he [gave], if it is one of those that [thing] means. */
internal fun World.code(
    thing: Target,
    gave: Target? = null,
): Int {
    val means = meanings(thing, nextSeq).map { it.code() }
    return gave?.byRow()?.code()?.takeIf { it in means } ?: means.first()
}

private fun Target.code(): Int = byRow().address.hashCode()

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
    things.firstOrNull { meanings(it, before).first().code() == number.index }?.let { return it }
    return things.firstNotNullOfOrNull { thing -> meanings(thing, before).find { it.code() == number.index } }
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

/**
 * [thing] once for every row that holds its words. An update may put them into an earlier row too, and he gave one of them.
 * [before] is the first row that was not there yet when he answered.
 */
private fun World.meanings(
    thing: Target,
    before: Int,
): List<Target> {
    if (thing is Target.Message) {
        val rows = threads[thing.thread]?.items.orEmpty().takeWhile { it.seq < before }
        return rows.bubblesOf(thing).map { thing.copy(row = it.seq) }.ifEmpty { listOf(thing) }
    }
    val parts = mutableMapOf<Target, List<Target>>()
    thing.withParts { part -> part.also { parts[it] = meanings(it, before) } }
    val most = parts.values.maxOfOrNull { it.size } ?: return listOf(thing)
    return List(most) { place -> thing.withParts { parts.getValue(it).run { getOrNull(place) ?: first() } } ?: thing }
}

private fun Target.byRow(): Target =
    if (this is Target.Message) row?.let { rowIn(thread, it) } ?: this else withParts { it.byRow() } ?: this
