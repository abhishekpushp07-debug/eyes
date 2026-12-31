package studio.app.dev

import java.io.IOException

/** One serialized rehearsal session. A redraw has no save, completion or dispatch authority. */
internal object HotReload {
    data class Edition(val episodeKey: String, val contentHash: String, val structureHash: String)
    data class Row(val anchor: String, val line: Int, val words: String)
    data class Frame<W>(val world: W, val hash: Long, val rows: List<Row>, val shown: Int = rows.size) {
        val line get() = rows.getOrNull((shown - 1).coerceAtLeast(0))?.line
    }

    data class Entry<I>(val site: String, val input: I, val result: String)
    data class Accepted<W>(val site: String, val result: String, val frame: Frame<W>)
    data class Active<W, I>(val edition: Edition, val journal: List<Entry<I>>, val frame: Frame<W>)
    data class Redraw<W, I, H>(val active: Active<W, I>, val history: H, val notice: String)

    // Bind start to the saved carry and seed. Rebuild finished views independently from saved compact replays.
    class Pack<W, I, H>(
        val edition: Edition,
        val start: () -> Frame<W>?,
        val advance: (W, I) -> Accepted<W>?,
        val history: () -> H?,
    )

    // A throwing read can also yield to a plan change. Observe it once before the caller can restore it.
    private inline fun <T> read(selected: () -> Any?, block: () -> T): T = try {
        block()
    } catch (failure: Throwable) {
        try {
            selected().let { Unit }
        } catch (other: Throwable) {
            // The owner handles missing IO replies. Never hide cancellation or a fault behind one.
            if (failure is IOException && other !is IOException) {
                other.addSuppressed(failure)
                throw other
            }
            if (other !== failure) failure.addSuppressed(other)
        }
        throw failure
    }

    /** Select before reading. Load only the observer's checked, immutable occurrence and discard stale work. */
    fun <P : Any, W, I, H : Any> changed(
        accepted: P,
        selected: () -> P?,
        old: Active<W, I>,
        load: (P) -> Pack<W, I, H>?,
    ): Redraw<W, I, H>? {
        if (selected() !== accepted) return null
        // Even an unavailable reply can yield to a plan change. Observe it before interpreting the reply.
        val pack = read(selected) { load(accepted) }
        if (selected() !== accepted || pack == null) return null
        val next = pack.edition
        if (next.episodeKey != old.edition.episodeKey || next.contentHash.isBlank()) return null
        val same = next.contentHash == old.edition.contentHash
        val compatible = same || next.structureHash.isNotBlank() && next.structureHash == old.edition.structureHash
        val start = read(selected, pack.start)
        if (selected() !== accepted || start == null) return null
        var frame: Frame<W> = start
        // Retained readers can disappear too. Keep each fitting input without reopening the journal.
        val reader = read(selected) { old.journal.iterator() }
        if (selected() !== accepted) return null
        val journal = mutableListOf<Entry<I>>()
        var rejected = false
        while (true) {
            val entry = read(selected) { if (reader.hasNext()) reader.next() else null }
            if (selected() !== accepted) return null
            if (entry == null) break
            val trial = read(selected) { pack.advance(frame.world, entry.input) }
            if (selected() !== accepted) return null
            // A still-legal index may now select a different question or give a different result.
            if (trial == null || trial.site != entry.site || trial.result != entry.result) {
                if (compatible) return null
                rejected = true
                break
            }
            frame = trial.frame
            journal += entry
        }
        val kept = journal.size
        // The reader may recycle its list while the outgoing renderer is still draining.
        frame = frame.copy(rows = read(selected) { frame.rows.toList() })
        if (selected() !== accepted) return null
        val reason = when {
            rejected && kept == 0 -> "Restarted from carry"
            rejected -> "Stopped before input ${kept + 1}"
            else -> {
                if (compatible && frame.hash != old.frame.hash) return null
                // Map the reveal cursor by stable source occurrence, never by a reused sequence number.
                val shown = old.frame.shown
                if (shown == 0) {
                    frame = frame.copy(shown = 0)
                } else {
                    val prior = read(selected) { old.frame.rows.toList() }
                    if (selected() !== accepted || shown !in 1..prior.size) return null
                    val anchor = prior[shown - 1].anchor
                    if (anchor.isBlank() || prior.count { it.anchor == anchor } != 1) return null
                    val index = frame.rows.indexOfFirst { it.anchor == anchor }
                    if (index != frame.rows.indexOfLast { it.anchor == anchor }) return null
                    if (index >= 0) frame = frame.copy(shown = index + 1)
                    else if (compatible) return null
                }
                when {
                    same -> "Replayed"
                    compatible -> "Updated wording"
                    else -> "Replayed $kept inputs"
                }
            }
        }
        val line = frame.line ?: return null
        if (line <= 0 || frame.shown !in 0..frame.rows.size) return null
        val active = Active(next, journal, frame)
        if (selected() !== accepted) return null
        val history = read(selected, pack.history)
        if (selected() !== accepted || history == null) return null
        return Redraw(active, history, "$reason at line $line.")
    }
}
