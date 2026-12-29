package studio.engine.director

/** One serial writer retained outside both save copies. Only a trusted new boundary may call begin. */
internal class GateControl(
    private val nowEpochMs: () -> Long,
    private val selectedOccurrence: () -> Long?,
) {
    enum class Reason { NextDay, StoryHour }
    data class SetGate(val untilEpochMs: Long, val reason: Reason)
    data object OpenNow
    data class Saved(val occurrence: Long, val gate: SetGate?)
    enum class Result { Held, Waiting, Released }

    /** Owned by the handover writer outside both restorable copies. Null current means spent. */
    data class Receipt(val initial: Saved, val setAt: Long, val current: Saved? = initial)

    interface Journal {
        fun selected(): Receipt?
        // Atomically check the authorized selection and full prior receipt before replacing it.
        fun replace(previous: Receipt, next: Receipt): Boolean
    }

    companion object {
        fun recover(
            authorized: Long?,
            journal: Journal,
            nowEpochMs: () -> Long,
            effectiveEnd: (Long, Long, Long) -> Long,
            reveal: () -> Unit,
        ): GateControl? {
            if (authorized == null || authorized <= 0) return null
            val receipt = journal.selected() ?: return null
            val current = receipt.current ?: return null
            val original = receipt.initial.gate
            val gate = current.gate
            if (receipt.initial.occurrence != authorized || current.occurrence != authorized) return null
            if (original != null && receipt.setAt > original.untilEpochMs) return null
            if (gate != null && (original == null || gate.reason != original.reason ||
                    gate.untilEpochMs > original.untilEpochMs)) return null
            // A peer can shorten or clear the gate without changing the occurrence.
            var prior = receipt
            return GateControl(nowEpochMs, {
                prior.current?.occurrence?.takeIf { journal.selected() == prior }
            }).apply {
                high = Long.MAX_VALUE
                saved = current
                start = reveal
                if (gate != null && original != null) {
                    capAt = { now -> effectiveEnd(receipt.setAt, original.untilEpochMs, now) }
                }
                advance = { next ->
                    val updated = prior.copy(current = next)
                    journal.replace(prior, updated).also { if (it) prior = updated }
                }
            }
        }
    }

    private var advance: ((Saved?) -> Boolean)? = null

    private fun publish(next: Saved?): Boolean {
        val commit = advance
        if (commit != null) {
            // A failed or ambiguous write retires this handle before any reveal can run.
            saved = null
            if (!commit(next)) return false
        }
        saved = next
        return true
    }

    private var high = 0L
    private var busy = false
    private var capAt: ((Long) -> Long)? = null
    private var start: (() -> Unit)? = null
    var saved: Saved? = null
        private set

    fun begin(occurrence: Long, gate: SetGate?, reveal: () -> Unit): Saved? {
        if (busy || occurrence <= high) return null
        capAt = null
        high = occurrence
        start = reveal
        return Saved(occurrence, gate).also { saved = it }
    }

    /** Supply the original interval at the live boundary, never from either saved projection. */
    fun beginTimed(
        occurrence: Long,
        gate: SetGate,
        setAt: Long,
        effectiveEnd: (Long, Long, Long) -> Long,
        reveal: () -> Unit,
    ): Saved? {
        if (setAt > gate.untilEpochMs) return null
        val boundary = begin(occurrence, gate, reveal) ?: return null
        capAt = { now -> effectiveEnd(setAt, gate.untilEpochMs, now) }
        return boundary
    }

    fun withdraw(occurrence: Long) {
        if (saved?.occurrence == occurrence) {
            capAt = null
            saved = null
            start = null
        }
    }

    /** Recheck the engine handover even for an immediate exit. A missing pack keeps the gate cleared. */
    fun resume(copy: Saved, intent: OpenNow? = null, available: () -> Boolean): Result {
        if (busy || copy != saved) return Result.Held
        busy = true
        try {
            val gate = copy.gate
            val now = if (gate != null && intent == null) nowEpochMs() else null
            val end = if (now != null && gate != null) {
                minOf(gate.untilEpochMs, capAt?.invoke(now) ?: gate.untilEpochMs)
            } else null
            if (selectedOccurrence() != copy.occurrence || saved != copy) return Result.Held
            if (gate != null && now != null && end != null && now < end) {
                if (end != gate.untilEpochMs && !publish(copy.copy(gate = gate.copy(untilEpochMs = end)))) {
                    return Result.Held
                }
                return Result.Waiting
            }
            capAt = null
            if (gate != null && !publish(copy.copy(gate = null))) return Result.Held
            if (!available() || selectedOccurrence() != copy.occurrence) return Result.Held
            val release = start ?: return Result.Held
            // A lost reply can follow a successful reveal. Never repeat that attempt from a save.
            if (!publish(null)) return Result.Held
            start = null
            release()
            return Result.Released
        } finally {
            busy = false
        }
    }
}
