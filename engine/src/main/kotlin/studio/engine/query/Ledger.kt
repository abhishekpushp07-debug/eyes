package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.script.model.groupContact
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

    /** Lines of the table that have come true, and what the script itself says somebody learned. */
    fun known(who: ContactId): PersistentList<Ledgers.Knows> {
        val told =
            table.told.filter { it.to == who }.mapNotNull { row ->
                moment(row)?.let { Ledgers.Knows(row.fact, row.wording, it, row.by, row.on, row.watch) }
            }
        return (told + learned(who)).sortedBy { it.seq }.toPersistentList()
    }

    fun versions(fact: FactId): PersistentList<Ledgers.Version> {
        val player = frame.view.raw.player
        return table.told
            .filter { it.fact == fact && it.by == player && it.on != null }
            .mapNotNull { row -> moment(row)?.let { version(row, it) } }
            .distinctBy { it.seq }
            .sortedBy { it.seq }
            .toPersistentList()
    }

    private fun version(
        row: Told,
        seq: Int,
    ): Ledgers.Version? {
        val thread = row.on ?: return null
        val rows = frame.view.items(OpContext.InThread(thread))
        val bubble = rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.Bubble
        val words = bubble?.body as? Body.Text ?: return null
        return Ledgers.Version(thread, seq, words.text)
    }

    private fun learned(who: ContactId): List<Ledgers.Knows> =
        frame.view.pills(LedgerTable.FACT_LEARNED).mapNotNull { pill ->
            val fields = pill.event.fields
            val person =
                frame.view.raw.cast
                    .groupContact(fields["who"].orEmpty())
                    ?.id
            val fact = fields["fact"]?.let { FactId.of(it).getOrNull() }
            if (person != who || fact == null) return@mapNotNull null
            Ledgers.Knows(fact, fields["wording"].orEmpty(), pill.seq, by = null, on = null, watch = null)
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

private const val START = 0
private const val FIRST = 1
