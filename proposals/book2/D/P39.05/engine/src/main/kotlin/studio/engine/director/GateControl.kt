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
                if (end != gate.untilEpochMs) saved = copy.copy(gate = gate.copy(untilEpochMs = end))
                return Result.Waiting
            }
            capAt = null
            saved = copy.copy(gate = null)
            if (!available() || selectedOccurrence() != copy.occurrence) return Result.Held
            val release = start ?: return Result.Held
            // A lost reply can follow a successful reveal. Never repeat that attempt from a save.
            withdraw(copy.occurrence)
            release()
            return Result.Released
        } finally {
            busy = false
        }
    }
}
