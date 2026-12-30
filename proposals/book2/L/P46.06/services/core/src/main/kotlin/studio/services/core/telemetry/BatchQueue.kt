package studio.services.core.telemetry

import java.nio.ByteBuffer
import java.util.zip.CRC32
import studio.services.core.consent.Purpose
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage

// P10.04 adapter must remove abandoned staging files on open and replace the full snapshot atomically.
interface QueueFile {
    fun read(): ByteArray
    fun replace(bytes: ByteArray)
    fun reportCorruptSnapshot()
}

private const val MAX_BYTES = 256 * 1024
private const val MAX_BATCHES = 200
private const val HEADER = 1 + 4 + 16 + 4
private const val BODY_DAYS = 7L
private const val REFERENCE_DAYS = 30

// Single writer. Only a successful file replacement commits a change.
class BatchQueue(
    private val file: QueueFile,
    private val deletionPending: () -> Boolean,
    private val day: () -> Int
) {
    constructor(file: QueueFile, day: () -> Int) : this(file, { false }, day)

    private data class Entry(val purpose: Purpose?, val day: Int, val id: BatchId, val body: ByteArray)

    // A purge can start and finish inside day(), leaving the pending flag unchanged.
    private val purges = mutableMapOf<Purpose, Any>()

    private fun openDay(purpose: Purpose): Int? {
        if (deletionPending()) return null
        val before = purges[purpose]
        val now = day()
        return now.takeUnless { deletionPending() || purges[purpose] !== before }
    }

    fun append(purpose: Purpose, id: BatchId, body: ByteArray): Boolean {
        val today = openDay(purpose) ?: return false
        return edit(now = today) { rows, now ->
            if (body.size !in 1..32768 || rows.any { it.id == id }) return@edit false
            val reserved = 4 + HEADER * rows.count { it.purpose == null }
            val entry = Entry(purpose, now, id, body)
            if (reserved + cost(entry) > MAX_BYTES) return@edit false
            rows += entry
            true
        }
    }

    fun pending(purpose: Purpose): List<BatchId> {
        val today = openDay(purpose) ?: return emptyList()
        return edit(now = today) { rows, _ -> rows.filter { it.purpose == purpose }.map { it.id } }
    }

    // Look up only after checking the current grant, on the same writer, immediately before dispatch.
    fun body(purpose: Purpose, id: BatchId): ByteArray? {
        val today = openDay(purpose) ?: return null
        return edit(now = today) { rows, _ -> rows.find { it.purpose == purpose && it.id == id }?.body }
    }

    // Budget space for a deletion id even before a usage attempt.
    private fun cost(row: Entry) = HEADER + row.body.size + if (row.purpose == Usage) HEADER else 0

    enum class Reservation { First, Retry }

    // One synchronous gate at a time. Neither the selection nor its reservation holds payload bytes.
    class UsageSelection internal constructor(val id: BatchId, internal val written: Int)
    private var selected: UsageSelection? = null
    private var claimed = false
    private var reserved: UsageSelection? = null
    private var previousDay: Int? = null

    fun selectUsage(): UsageSelection? {
        val before = selected
        val wasClaimed = claimed
        val today = openDay(Usage) ?: return null
        if (selected !== before || claimed != wasClaimed) return null
        selected = edit(now = today) { rows, _ ->
            rows.firstOrNull { it.purpose == Usage }?.let { UsageSelection(it.id, it.day) }
        }
        claimed = false
        return selected
    }

    fun reserveUsage(selection: UsageSelection): Reservation? =
        if (selection === selected && !claimed) reserveUsage(selection.id, selection) else null

    // The final window can cross the expiry boundary after the body was read.
    fun freshUsage(selection: UsageSelection): Boolean {
        val today = openDay(Usage) ?: return false
        return today.toLong() - selection.written in 0L until BODY_DAYS
    }

    // Final identity checks on the single writer must not start another storage read.
    fun currentUsage(selection: UsageSelection): Boolean = selection === selected && selection === reserved

    fun usageBody(selection: UsageSelection): ByteArray? =
        if (currentUsage(selection)) body(Usage, selection.id)?.takeIf { currentUsage(selection) } else null

    // Only a provably unsent attempt can undo its own reservation, even after withdrawal.
    fun cancelUsage(selection: UsageSelection) {
        if (selection !== reserved) return
        edit(cancelling = true) { rows, now ->
            if (selection !== reserved) return@edit
            val index = rows.indexOfFirst { it.purpose == null && it.id == selection.id }
            if (index < 0) return@edit
            val prior = previousDay
            if (prior == null || now.toLong() - prior >= REFERENCE_DAYS) rows.removeAt(index)
            else rows[index] = rows[index].copy(day = prior)
            if (now < 0 && selection === selected) rows.removeAll { it.purpose == Usage && it.id == selection.id }
        }
    }

    // A reply can outlive its body. Only the original reservation can settle the attempt.
    fun finishUsage(selection: UsageSelection, accepted: Boolean) {
        if (selection !== reserved) return
        edit { rows, now ->
            if (selection !== reserved) return@edit
            val reference = rows.find { it.purpose == null && it.id == selection.id } ?: return@edit
            if (selection === selected) rows.removeAll { it.purpose == Usage && it.id == selection.id }
            // A rejection on retry cannot rule out an earlier delivery.
            if (accepted || previousDay == null) rows.remove(reference)
            if (accepted) rows += reference.copy(day = maxOf(reference.day, now))
        }
        if (selection === reserved) reserved = null
    }

    // Write the deletion id before handing off bytes. Keep the original body age for retries.
    fun reserveUsage(id: BatchId): Reservation? = reserveUsage(id, null)

    private fun reserveUsage(id: BatchId, selection: UsageSelection?): Reservation? {
        val today = openDay(Usage) ?: return null
        if (selection != null && (selection !== selected || claimed)) return null
        var prior: Int? = null
        val kind = edit(now = today) { rows, now ->
            if (rows.none { it.purpose == Usage && it.id == id }) return@edit null
            val index = rows.indexOfFirst { it.purpose == null && it.id == id }
            if (index >= 0) prior = rows.removeAt(index).day
            rows += Entry(null, maxOf(now, prior ?: now), id, byteArrayOf())
            if (prior == null) Reservation.First else Reservation.Retry
        } ?: return null
        if (selection != null) {
            claimed = true
            reserved = selection
            previousDay = prior
        }
        return kind
    }

    fun discard(purpose: Purpose, id: BatchId): Boolean =
        edit { rows, _ -> rows.removeAll { it.purpose == purpose && it.id == id } }

    fun clear(purpose: Purpose) {
        edit { rows, _ -> rows.removeAll { it.purpose == purpose } }
        purges[purpose] = Any()
    }

    fun clearPending() {
        edit { rows, _ -> rows.removeAll { it.purpose != null } }
        for (purpose in Purpose.entries) purges[purpose] = Any()
    }

    // A deletion requested inside a synchronous post must wait for the reply or interruption.
    private var outstanding = 0

    fun <T> withPost(post: () -> T): T {
        outstanding++
        return try {
            post()
        } finally {
            outstanding--
        }
    }

    // The selection shrinks on each committed removal, even if the ID is immediately reused.
    private var deleting: MutableSet<BatchId>? = null

    internal fun withDeletionSelection(send: (Set<BatchId>) -> Boolean): Boolean {
        if (outstanding != 0) return false
        check(deleting == null)
        val ids = remembered().toMutableSet()
        deleting = ids
        return try {
            send(ids)
        } finally {
            deleting = null
        }
    }

    // The clock read may have narrowed the live selection after the caller copied its acknowledgement.
    fun forget(ids: Set<BatchId>) {
        edit { rows, _ ->
            rows.removeAll { it.purpose == null && it.id in ids && deleting?.contains(it.id) != false }
        }
    }

    fun sent(id: BatchId): Boolean = record(id, null)

    // Snapshot the startup cohort without retaining report bytes across the gate.
    class CrashSelection internal constructor(val id: BatchId) {
        internal var reserved = false
    }
    private val crashes = mutableMapOf<BatchId, CrashSelection>()

    fun selectCrashes(): List<CrashSelection> {
        crashes.clear()
        val pending = pending(Diagnostics)
        if (crashes.isNotEmpty()) return emptyList()
        return pending.map { id -> CrashSelection(id).also { crashes[id] = it } }
    }

    fun pendingCrash(ticket: CrashSelection): Boolean =
        !ticket.reserved && ticket.id in pending(Diagnostics) && crashes[ticket.id] === ticket

    fun reserveCrash(ticket: CrashSelection): ByteArray? {
        if (crashes[ticket.id] !== ticket || ticket.reserved) return null
        val today = openDay(Diagnostics) ?: return null
        val body = edit(admitting = ticket, now = today) { rows, now ->
            if (crashes[ticket.id] !== ticket || ticket.reserved) return@edit null
            val row = rows.find { it.purpose == Diagnostics && it.id == ticket.id } ?: return@edit null
            rows.remove(row)
            rows += Entry(null, now, ticket.id, byteArrayOf())
            row.body
        } ?: return null
        if (crashes[ticket.id] !== ticket) return null
        ticket.reserved = true
        return body
    }

    fun ownsCrash(ticket: CrashSelection): Boolean = ticket.reserved && crashes[ticket.id] === ticket

    fun currentCrash(ticket: CrashSelection): Boolean =
        ticket.reserved && ticket.id in remembered() && crashes[ticket.id] === ticket

    fun finishCrash(ticket: CrashSelection, rejected: Boolean) {
        if (!ownsCrash(ticket)) return
        if (rejected) edit { rows, _ ->
            rows.removeAll { it.purpose == null && it.id == ticket.id && ownsCrash(ticket) }
        }
        crashes.remove(ticket.id, ticket)
    }

    // Only for a confirmed dispatch on the single writer. Its body may expire during the call.
    fun accepted(id: BatchId): Boolean = record(id, id)

    private fun record(id: BatchId, admitted: BatchId?): Boolean = edit(admitted) { rows, now ->
        val index = rows.indexOfFirst { it.purpose != null && it.id == id }
        if (index < 0) return@edit false
        rows.removeAt(index)
        rows.removeAll { it.purpose == null && it.id == id }
        rows += Entry(null, now, id, byteArrayOf())
        true
    }

    fun remembered(): List<BatchId> =
        edit { rows, _ -> rows.filter { it.purpose == null }.map { it.id } }

    private fun checksum(bytes: ByteArray): Int = CRC32().apply {
        update(bytes, 4, bytes.size - 4)
    }.value.toInt()

    private fun decode(previous: ByteArray, now: Int, admitted: BatchId?): MutableList<Entry>? {
        val input = ByteBuffer.wrap(previous)
        if (previous.isEmpty()) return mutableListOf()
        if (previous.size !in (4 + HEADER)..MAX_BYTES || input.int != checksum(previous)) return null
        val rows = mutableListOf<Entry>()
        val byId = HashMap<BatchId, Entry>()
        val conflicts = mutableSetOf<BatchId>()
        while (input.hasRemaining()) {
            if (input.remaining() < HEADER) return null
            val tag = input.get().toInt()
            if (tag !in 0..Purpose.entries.size) return null
            val purpose = if (tag == 0) null else Purpose.entries[tag - 1]
            val written = input.int
            val id = BatchId(input.long, input.long)
            val length = input.int
            if (written < 0 || length !in 0..32768 || length > input.remaining()) return null
            if ((length == 0) != (purpose == null)) return null
            val body = ByteArray(length)
            input.get(body)
            val entry = Entry(purpose, written, id, body)
            val prior = byId.put(id, entry)
            if (prior != null) {
                // The sole legal pair is a usage body followed by its deletion reservation.
                if (prior.purpose != Usage || purpose != null) conflicts += id
                if (prior.purpose == null && (purpose != null || prior.day > written)) byId[id] = prior
            }
            val age = now.toLong() - written
            // Fail closed on future payloads. Keep prior deletion references across a clock rollback.
            val keep = when {
                now < 0 -> true // A broken clock during cancellation cannot date unrelated rows.
                purpose == null -> age < REFERENCE_DAYS
                else -> id == admitted || age in 0L until BODY_DAYS
            }
            if (keep) rows += entry
        }
        if (conflicts.isNotEmpty()) {
            file.reportCorruptSnapshot()
            // Discard ambiguous bodies. Preserve only the newest existing reference, with its original day.
            rows.removeAll { it.id in conflicts && (it.purpose != null || it !== byId[it.id]) }
        }
        return rows
    }

    private fun <T> edit(
        admitted: BatchId? = null,
        admitting: CrashSelection? = null,
        cancelling: Boolean = false,
        now: Int = day(),
        change: (MutableList<Entry>, Int) -> T
    ): T {
        // Cancellation only rolls back a reservation. It never writes a negative day.
        require(now >= 0 || cancelling)
        val previous = file.read()
        val rows = decode(previous, now, admitted) ?: run {
            file.reportCorruptSnapshot()
            mutableListOf()
        }
        val selection = selected?.let { pick -> rows.find { it.purpose == Usage && it.id == pick.id } }
        val reference = reserved?.let { pick -> rows.find { it.purpose == null && it.id == pick.id } }
        val reports = if (crashes.isEmpty()) null else rows.filter { it.id in crashes }.associateBy { it.id }
        val originals = deleting?.let { rows.filter { it.purpose == null }.associateBy { it.id } }
        val result = change(rows, now)
        val covered = rows.filter { it.purpose == null }.mapTo(mutableSetOf()) { it.id }
        fun budget(row: Entry) = cost(row) - if (row.purpose == Usage && row.id in covered) HEADER else 0
        var bytes = 4 + rows.sumOf(::budget)
        var pending = rows.count { it.purpose != null }
        while (pending > MAX_BATCHES || bytes > MAX_BYTES) {
            val first = rows.indexOfFirst { it.purpose != null }
            check(first >= 0)
            bytes -= budget(rows.removeAt(first))
            pending--
        }
        val output = ByteBuffer.allocate(if (rows.isEmpty()) 0 else 4 + rows.sumOf { HEADER + it.body.size })
        if (rows.isNotEmpty()) output.putInt(0)
        for (row in rows) {
            output.put((row.purpose?.let { it.ordinal + 1 } ?: 0).toByte())
            output.putInt(row.day).putLong(row.id.high).putLong(row.id.low)
            output.putInt(row.body.size).put(row.body)
        }
        if (rows.isNotEmpty()) output.putInt(0, checksum(output.array()))
        if (!previous.contentEquals(output.array())) file.replace(output.array())
        // Entry identity survives this edit only while the original row remains in the snapshot.
        if (selection == null || rows.none { it === selection }) selected = null
        if (reference == null || rows.none { it === reference }) reserved = null
        if (reports != null) {
            val kept = rows.filter { it === reports[it.id] }.mapTo(mutableSetOf()) { it.id }
            // The only allowed identity change is this selection's own body-to-reference transition.
            crashes.entries.removeAll { it.value !== admitting && it.key !in kept }
        }
        if (originals != null) {
            val survivors = rows.filter { it === originals[it.id] }.mapTo(mutableSetOf()) { it.id }
            deleting?.retainAll(survivors)
        }
        return result
    }
}
