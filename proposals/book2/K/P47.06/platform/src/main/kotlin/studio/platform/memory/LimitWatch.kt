package studio.platform.memory

/** A local policy draft. The foreground owner serializes checks and startup decisions. */
internal object LimitWatch {
    /**
     * Synthetic input for one classification window only. The key is an equivalence
     * label local to this batch. Duplicate observations must share a label. Never
     * concatenate windows, retain labels, or substitute a durable identifier.
     * A missing key cannot prove distinctness. Unknown producing versions are excluded.
     */
    data class Exit(val versionCode: Long?, val key: Long?, val memoryLimit: Boolean) {
        override fun toString() = "Exit(versionCode=$versionCode, memoryLimit=$memoryLimit)"
    }

    /** Null means none observed. Keep only the per-version one-or-many aggregate. */
    data class History(val versionCode: Long, val locked: Boolean)

    enum class Limits { NONE, ONE, AT_LEAST_TWO }

    enum class Notice { LIGHTER_THIS_START, LIGHTER_THIS_VERSION }

    sealed interface Decision
    data object Unsupported : Decision

    data class Start(val history: History?, val notice: Notice?) : Decision {
        // The caller combines this with the user's preference and other reasons for Lite.
        val forceLighter: Boolean get() = history?.locked == true || notice != null
    }

    /** One local P46.13 read. Even a retry with the same bounds gets a new request. */
    class Interval(val saved: History?, val afterExclusiveMillis: Long, val throughInclusiveMillis: Long)

    sealed interface Proof { val request: Interval }

    /**
     * Volatile, source-certified bounds of the singleton under continuous local ordering.
     * Supply only after excluding all earlier contributors or confirming a covered replay.
     * Wall time, day diagnostics and batch labels alone cannot issue this evidence.
     */
    class SameDay(
        override val request: Interval,
        val firstMillis: Long,
        val lastMillis: Long,
        val elapsedMillis: Long,
    ) : Proof {
        fun classify(): Limits? {
            val cursor = request.afterExclusiveMillis
            if (cursor < 0 || firstMillis < 0 || firstMillis > lastMillis ||
                lastMillis > request.throughInclusiveMillis || elapsedMillis !in 0L..DAY ||
                firstMillis / DAY != cursor / DAY || lastMillis / DAY != cursor / DAY) return null
            return when {
                firstMillis > cursor -> Limits.AT_LEAST_TWO
                lastMillis <= cursor -> Limits.NONE
                else -> null
            }
        }
    }

    private const val DAY = 86_400_000L

    /**
     * The source certifies continuous order and exclusion of every previously counted event.
     * Omit on reset, rebase, or missing coverage. A newer day alone cannot supply this assertion.
     */
    class Separation(
        override val request: Interval,
        val coveredThroughDay: Long,
        val firstDay: Long,
        val throughDay: Long,
        val elapsedMillis: Long,
    ) : Proof {
        fun disjoint(): Boolean = coveredThroughDay >= 0 && firstDay > coveredThroughDay &&
            throughDay >= firstDay && throughDay - firstDay <= 1 && elapsedMillis in 0L..DAY
    }

    /** Confirm both the classification and any separation proof under current source authority. */
    class Scan(val exits: Iterable<Exit>, val separation: Proof? = null, val completion: () -> Interval?)

    /**
     * Read the entire startup interval. The one-day bound applies only to cross-window comparison.
     * Null or an interrupted read leaves history, the committed boundary and the internal log untouched.
     */
    fun readStartup(
        versionCode: Long,
        saved: History?,
        afterExclusiveMillis: Long,
        throughInclusiveMillis: Long,
        source: (Interval) -> Scan,
    ): Decision? {
        require(afterExclusiveMillis <= throughInclusiveMillis)
        val request = Interval(saved, afterExclusiveMillis, throughInclusiveMillis)
        val scan = source(request)
        val limits = countWindow(versionCode, scan.exits)
        if (scan.completion() !== request) return null
        val proof = scan.separation
        if (proof != null && proof.request !== request) return null
        if (saved?.versionCode != versionCode || saved.locked || limits != Limits.ONE) {
            return onStart(versionCode, saved, limits)
        }
        val total = when (proof) {
            is SameDay -> proof.classify()
            is Separation -> if (proof.disjoint()) Limits.AT_LEAST_TWO else null
            null -> null
        } ?: return Unsupported
        return onStart(versionCode, saved, total)
    }

    /** The store owns the boundary. No exit time, label or local proof enters policy history. */
    class Checkpoint(val history: History?, val throughMillis: Long, val pending: Notice? = null) {
        fun forceLighter(versionCode: Long) = history?.versionCode == versionCode && (history.locked || pending != null)
    }

    /**
     * Serialized after the first frame. The store must replace the exact expected snapshot
     * and append the supplied log entry in one transaction, or change neither. On failure
     * reload from the store. A pending first notice follows a retry into a later interval.
     */
    fun applyStartup(
        versionCode: Long,
        saved: Checkpoint,
        throughMillis: Long,
        replace: (expected: Checkpoint, next: Checkpoint, log: Notice?) -> Boolean,
        source: (Interval) -> Scan,
    ): Decision? {
        require(saved.throughMillis <= throughMillis)
        val sameVersion = saved.history?.versionCode == versionCode
        var current = saved
        if (saved.pending == null || !sameVersion || saved.throughMillis != throughMillis) {
            val start = readStartup(versionCode, saved.history, saved.throughMillis, throughMillis, source)
            if (start !is Start) return start
            val carry = sameVersion && start.notice == null
            current = Checkpoint(start.history, throughMillis, if (carry) saved.pending else start.notice)
            if (!replace(saved, current, if (carry) null else saved.pending)) return null
        }
        val notice = current.pending
        if (notice != null && !replace(current, Checkpoint(current.history, throughMillis), notice)) return null
        return Start(current.history, notice)
    }

    /** Reduce one complete batch. No keys survive this call in policy state. */
    fun countWindow(versionCode: Long, exits: Iterable<Exit>): Limits {
        var any = false
        var first: Long? = null
        var multiple = false
        for (exit in exits) {
            if (exit.versionCode != versionCode || !exit.memoryLimit) continue
            any = true
            if (exit.key == null) continue
            if (first == null) first = exit.key
            else if (first != exit.key) multiple = true
        }
        // Drain the entire bounded scan. A failed tail invalidates the read.
        if (multiple) return Limits.AT_LEAST_TWO
        return if (any) Limits.ONE else Limits.NONE
    }

    /** Pure transition for fixtures. Use applyStartup for a committed decision. */
    fun onStart(versionCode: Long, saved: History?, exits: Iterable<Exit>): Start =
        onStart(versionCode, saved, countWindow(versionCode, exits))

    /** Raw counts carry no ordering proof. Only readStartup may supply a proven total. */
    fun onStart(versionCode: Long, saved: History?, limits: Limits): Start {
        val history = saved?.takeIf { it.versionCode == versionCode }
        return when {
            history?.locked == true -> Start(history, null)
            limits == Limits.AT_LEAST_TWO ->
                Start(History(versionCode, locked = true), Notice.LIGHTER_THIS_VERSION)
            limits == Limits.ONE && history == null ->
                Start(History(versionCode, locked = false), Notice.LIGHTER_THIS_START)
            else -> Start(history, null)
        }
    }

    /** Registered pool totals for the debug overlay, including any unavoidable pinned excess. */
    data class Reading(
        val softBytes: Long,
        val hardBytes: Long,
        val peakBytes: Long,
        val action: BudgetAction,
    ) {
        val poolBytes: Long get() = action.remainingBytes
        val overHardByBytes: Long get() = action.overHardByBytes
    }

    /** Forward the action once at the next safe point. Overlay redraws reuse the reading. */
    fun check(budget: MemoryBudget, pressure: PressureLevel? = null): Reading {
        if (pressure != null) budget.onPressure(pressure)
        val action = budget.check()
        return Reading(budget.softBytes, budget.hardBytes, budget.peakBytes, action)
    }
}
