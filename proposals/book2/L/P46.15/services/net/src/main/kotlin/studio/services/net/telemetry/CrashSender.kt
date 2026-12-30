package studio.services.net.telemetry

import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentStore
import studio.services.core.consent.Purpose
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.telemetry.BatchId
import studio.services.core.telemetry.BatchQueue

enum class CrashBuild { Release, Debug, Internal }

data class CrashQuota(val start: Long = 0L, val day: Int = -1, val attempts: Int = 0) {
    init {
        require(start >= 0 && day >= -1 && attempts in 0..5)
        require(day >= 0 || attempts == 0)
    }
}

// One synchronous app writer. T is the scrubbed report supplied by the app, never a local guard file.
class CrashSender<T>(
    private val build: CrashBuild,
    private val queue: BatchQueue,
    private val consent: ConsentStore,
    private val day: () -> Int,
    private val window: () -> SendWindow,
    private val read: () -> CrashQuota,
    private val replace: (CrashQuota) -> Unit,
    private val gate: (Purpose) -> UsageGate,
    private val encode: (T, BatchId, Int) -> ByteArray?,
    private val post: (ByteArray) -> Int?
) {
    private var opened = 0L

    private fun grant(today: Int, now: SendWindow = window()): Granted? {
        if (build != CrashBuild.Release || now.deletionPending) return null
        return (consent.state(Diagnostics) as? Granted)?.takeIf { it.day in 0..today }
    }

    // Call exactly at the incident, never while scanning past local records after a grant.
    fun incident(start: Long, id: BatchId, report: T): Boolean {
        if (start <= 0 || opened != start || read().start != start) return false
        val today = day()
        val current = grant(today) ?: return false
        val body = encode(report, id, today) ?: return false
        if (current !== grant(day()) || read().start != start) return false
        return queue.append(Diagnostics, id, body)
    }

    // Monotonic startup number and attempt count are atomically replaced before any possible dispatch.
    fun start(start: Long) {
        val previous = read()
        if (start <= previous.start || build != CrashBuild.Release) return
        // The startup write can outlive a grant or overlap arrival of this launch's reports.
        val current = grant(day())
        val tickets = if (current == null) emptyList() else queue.selectCrashes()
        replace(previous.copy(start = start))
        if (current != null) {
            for (ticket in tickets) {
                if (!available(start, current)) break
                var active = true
                try {
                    gate(Diagnostics).send {
                        if (!active) return@send
                        active = false
                        if (!available(start, current)) return@send
                        val quota = read()
                        val today = day()
                        val used = if (today == quota.day) quota.attempts else 0
                        if (today < quota.day || used >= 5 || !queue.pendingCrash(ticket)) return@send
                        val reservation = CrashQuota(start, today, used + 1)
                        replace(reservation)
                        // A spent slot cannot be returned. Leave the unsent body queued if the window closed.
                        if (!available(start, current, reservation)) return@send
                        // Reserve a deletion reference even if the reply never arrives.
                        val body = queue.reserveCrash(ticket) ?: return@send
                        // A deletion can begin and finish while the final window is being sampled.
                        val ready = available(start, current, reservation)
                        if (!queue.currentCrash(ticket)) return@send
                        // The last queue read can cross midnight or a change of terms.
                        val rejected = !ready || consent.state(Diagnostics) !== current || day() != today ||
                            queue.withPost { post(body) } == 400
                        queue.finishCrash(ticket, rejected)
                    }
                } finally {
                    active = false
                }
            }
        }
        opened = start
    }

    private fun available(start: Long, current: Granted, reserved: CrashQuota? = null): Boolean {
        val now = window()
        val quota = read()
        val today = day()
        val slot = if (reserved == null) today > quota.day || (today == quota.day && quota.attempts < 5)
            else quota == reserved && today == reserved.day
        return now.online && now.openOrClosing && !now.handlingInput && !now.deletionPending &&
            quota.start == start && slot && current === grant(today, now)
    }
}
