package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.hasText
import studio.engine.vm.reference
import studio.engine.world.Pending
import studio.script.model.ir.Nothing
import studio.script.model.ir.Target

// What he has laid down and not handed in yet lies in the save, one part for each question that has a table. A part is
// a Target.Pick with the number of its question, and behind it the things in their order. Nothing is an empty place,
// and it stays where it is. A message is kept by its row, never by its words; the second number of the Pick only tells
// whether they are still the same. Only the tool knows what the things mean.

/** Each thing beside the question on whose table it lies. An older save has things without one. */
private fun List<Target>.byTable(): List<Pair<Int?, Target>> {
    var table: Int? = null
    return map { thing ->
        if (thing is Target.Pick) table = thing.index
        table to thing
    }
}

/** The things on the table of [question], as he left them. */
public fun SessionState.laid(question: Int): PersistentList<Target> =
    viewState.player.laid
        .byTable()
        .filter { (table, thing) -> table == question && thing !is Target.Pick }
        .map { it.second }
        .toPersistentList()

/** The [code] of the words that he read on this table. Null where no message lies. */
internal fun words(things: List<Target>): Int? =
    things
        .filterIsInstance<Target.Message>()
        .map { it.fragment }
        .ifEmpty { null }
        ?.joinToString("\n")
        ?.code

/** The code of the words as they were when he laid them there. Null when no message lay there, and in an older save. */
internal fun SessionState.wordsOf(question: Int): Int? =
    viewState.player.laid
        .filterIsInstance<Target.Pick>()
        .lastOrNull { it.index == question }
        ?.option

/** Only a question that is open in this playback has a table. The tables of the others stay as they are. */
internal fun SessionState.withLaid(intent: Intent.Lay): ViewState {
    val open = intent.playback == playback && status == SessionStatus.PLAYING && question(intent.question) != null
    if (!open) return viewState
    val others =
        viewState.player.laid
            .byTable()
            .filter { it.first != intent.question }
            .map { it.second }
    val things = intent.things.filter { it !is Target.Pick }.map(view.raw::reference)
    // Words that belong to no row stay out of the save, and their place stays empty.
    val laid =
        others + Target.Pick(intent.question, words(intent.things)) + things.map { if (it.hasText()) Nothing else it }
    if (laid.size > MAX_ENTRIES) return viewState
    return viewState.copy(player = viewState.player.copy(laid = laid.toPersistentList()))
}

/** A question that is over leaves nothing on its table. */
internal fun PersistentList<Target>.stillOpen(pending: Pending): PersistentList<Target> {
    val asked = pending.optional + pending.interaction
    val open = byTable().filter { (table) -> table == null || table in asked }
    return if (open.size == size) this else open.map { it.second }.toPersistentList()
}
