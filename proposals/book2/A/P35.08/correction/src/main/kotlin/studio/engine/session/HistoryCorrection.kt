package studio.engine.session

import studio.engine.query.NotebookPage
import studio.engine.session.HistoryRepair.*
import studio.engine.session.PageBoundary.Snapshot
import studio.engine.session.SeasonFlow.Stored
import studio.engine.world.Carry
import studio.engine.world.InteractionRecord
import studio.engine.world.Replay
import studio.kernel.PinId

/** One finished row in one verified selection. The session writer owns refresh and retires expired views. */
internal class HistoryCorrection(
    private val original: Snapshot,
    private val row: Stored,
    initialFit: Edition,
    endings: List<Closed>,
    sources: Map<PinId, Source>,
    private val selected: () -> Snapshot?,
) {
    interface Pack {
        val edition: Edition
        fun open(seed: Long, prior: Carry): Cursor?
        fun find(source: Source): Line?
    }

    /** Consume exactly one saved code or reject it. Report only irrevocably settled attempts, in index order. */
    interface Cursor {
        val ended: Boolean
        val settled: List<InteractionRecord>
        val lines: List<Line>
        fun consume(code: Int): Boolean
    }

    class Reading(val history: View, val pages: List<NotebookPage>)

    /** Identity is one installation occurrence. Reinstalling identical bytes also requires a fresh object. */
    class Packs(val current: Pack?, others: List<Pack> = emptyList()) {
        val others: List<Pack> = buildList { addAll(others) }
    }

    class Publication(private val reading: Reading, private val valid: () -> Boolean) {
        fun read(): Reading? = reading.takeIf { valid() }
    }

    private val endings = buildList { addAll(endings) }
    private val sources = buildMap { putAll(sources) }
    private val expected = row.result.attempts.associateBy { it.index }
    private var busy = false
    var lastFit = initialFit
        private set

    /** Check the same save and inventory at replay, publication and each subsequent display or pin action. */
    fun observe(observed: Packs, installed: () -> Packs?): Publication? {
        val valid = { selected() === original && installed() === observed }
        val reading = rebuild(observed.current, observed.others, valid) ?: return null
        return Publication(reading, valid)
    }

    fun refresh(current: Pack?, others: List<Pack> = emptyList()): Reading? =
        rebuild(current, others) { selected() === original }

    private fun rebuild(current: Pack?, others: List<Pack>, valid: () -> Boolean): Reading? {
        if (busy) return null
        busy = true
        try {
            if (!valid()) return null
            val records = original.checkpoint.results
            val index = row.key.episode - 1
            if (records.getOrNull(index) !== row || expected.size != row.result.attempts.size) return null
            if (records.withIndex().any { (i, r) -> r.key != row.key.copy(episode = i + 1) }) return null
            val prior = records.getOrNull(index - 1)?.result?.carry ?: Carry()
            val pages = buildList<NotebookPage> {
                for (page in original.pages) {
                    if (page.episode != row.key) continue
                    val words = page.written ?: return null
                    if (words.isEmpty() || words != page.bank || words.any { it.isBlank() }) return null
                    if (page.number < 0 || page.number >= (lastOrNull()?.number ?: Int.MAX_VALUE)) return null
                    if (words.size != page.lines.sumOf { line -> line.count { it == null } }) return null
                    add(page)
                }
            }
            // Stage the fit locally. An adapter callback may retire this selection during replay or pin lookup.
            val repair = HistoryRepair(row, lastFit, endings, sources)
            val history = repair.update(current?.checked(prior, valid), others.map { it.checked(prior, valid) })
            if (!valid()) return null
            lastFit = repair.lastFit
            return Reading(history, pages)
        } finally {
            busy = false
        }
    }

    private fun Pack.checked(prior: Carry, valid: () -> Boolean) = object : Installed {
        override val edition = this@checked.edition
        override fun find(source: Source) = if (valid()) this@checked.find(source) else null

        override fun replay(record: Replay): Trace {
            if (!valid()) return Trace(0, false, emptyList())
            val cursor = open(record.seed, prior) ?: return Trace(0, false, emptyList())
            var priorSettled = emptySet<Int>()
            fun consistent(): Boolean {
                val now = mutableSetOf<Int>()
                var last = -1
                for (attempt in cursor.settled) {
                    if (attempt.index <= last || expected[attempt.index] != attempt) return false
                    last = attempt.index
                    now.add(last)
                }
                if (!now.containsAll(priorSettled)) return false
                priorSettled = now
                return true
            }
            if (!consistent()) return Trace(0, false, emptyList())
            var clean = 0
            for (code in record.codes) {
                if (!valid() || cursor.ended || !cursor.consume(code)) return Trace(clean, false, emptyList())
                if (!consistent()) return Trace(clean, false, emptyList())
                clean++
            }
            if (!cursor.ended || cursor.settled != row.result.attempts) return Trace(clean, false, emptyList())
            return Trace(clean, true, buildList { addAll(cursor.lines) })
        }
    }
}
