package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.phone.holds
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.LedgerTable
import studio.script.model.story.Told

/** One published frame, the ledger of its episode and the order of events. */
internal class Ledger(
    private val frame: SessionState,
    private val table: LedgerTable,
) {
    private val now: Int = frame.view.revealed

    /** Lines of the table that have come true. */
    fun known(who: ContactId): PersistentList<Ledgers.Knows> {
        val told =
            table.told.filter { it.to == who }.mapNotNull { row ->
                moment(row)?.let { Ledgers.Knows(row.fact, row.wording, it, row.by, row.on, row.watch) }
            }
        return told.sortedBy { it.seq }.toPersistentList()
    }

    /** Only from the phone in hand, and only while the same lead held it: another lead's words are not his own. */
    fun versions(fact: FactId): PersistentList<Ledgers.Version> {
        val player = frame.view.raw.player
        val lead = Phones.inHand(frame)?.holder
        return table.told
            .filter { it.fact == fact && it.by == player && it.on?.let(::isHere) == true }
            .mapNotNull { row -> moment(row)?.let { version(row, it) } }
            .filter { Phones.handAt(frame, it.seq)?.holder == lead }
            .distinctBy { it.seq }
            .sortedBy { it.seq }
            .toPersistentList()
    }

    /** One message can carry two things. Each of the others stands there once. */
    fun others(message: Int): PersistentList<Ledgers.Version> =
        table.told
            .distinctBy { it.fact }
            .map { versions(it.fact) }
            .filter { mine -> mine.any { it.seq == message } }
            .flatten()
            .distinctBy { it.seq }
            .filter { it.seq != message }
            .sortedBy { it.seq }
            .toPersistentList()

    private fun isHere(chat: ThreadId): Boolean = frame.view.holds(OpContext.InThread(chat))

    private fun version(
        row: Told,
        seq: Int,
    ): Ledgers.Version? {
        val thread = row.on ?: return null
        val bubble = frame.view.row(OpContext.InThread(thread), seq) as? Item.Bubble
        // Whoever showed a thing wrote nothing. What comes first is the answer of the other.
        val words = bubble?.takeIf { it.from == row.by }?.body as? Body.Text ?: return null
        return Ledgers.Version(thread, seq, words.text)
    }

    /** The item that carried it, or null while it has not been played, was not chosen or is not yet on the screen. */
    private fun moment(row: Told): Int? {
        if (row.at == BEFORE_EPISODE) return START.takeIf { row.given.held(FIRST) }
        val option = row.option
        val question =
            frame.view.pack
                ?.ops
                ?.getOrNull(row.at) as? Op.Ask
        val seq =
            when {
                option == null -> frame.view.playedAt(row.at)
                question == null -> null
                else -> frame.view.answeredAt(Input.Choose(question.interaction, option))
            } ?: return null
        return seq.takeIf { it <= now && row.given.held(it) }
    }

    /** As it was then. Shutting a window later takes back nothing that was read through it. */
    private fun FlagExpr?.held(seq: Int): Boolean =
        this == null || terms.all { term -> (frame.view.setAt(term.flag)?.let { it < seq } ?: false) != term.negated }
}

internal fun RevealedWorld.row(
    context: OpContext,
    seq: Int,
): Item? = items(context).run { getOrNull(binarySearchBy(seq) { it.seq }) }

private const val START = 0
private const val FIRST = 1
