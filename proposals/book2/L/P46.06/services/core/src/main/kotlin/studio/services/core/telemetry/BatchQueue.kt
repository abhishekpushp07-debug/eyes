package studio.services.core.telemetry

import java.nio.ByteBuffer
import java.util.zip.CRC32
import studio.services.core.consent.Purpose

// P10.04 adapter must remove abandoned staging files on open and replace the full snapshot atomically.
interface QueueFile {
    fun read(): ByteArray
    fun replace(bytes: ByteArray)
    fun reportCorruptSnapshot()
}

private const val MAX_BYTES = 256 * 1024
private const val MAX_BATCHES = 200
private const val HEADER = 1 + 4 + 16 + 4

// Single writer. Only a successful file replacement commits a change.
class BatchQueue(
    private val file: QueueFile,
    private val deletionPending: () -> Boolean,
    private val day: () -> Int
) {
    constructor(file: QueueFile, day: () -> Int) : this(file, { false }, day)

    private data class Entry(val purpose: Purpose?, val day: Int, val id: BatchId, val body: ByteArray)

    fun append(purpose: Purpose, id: BatchId, body: ByteArray): Boolean {
        if (deletionPending()) return false
        return edit { rows, now ->
            if (body.size !in 1..32768 || rows.any { it.id == id }) return@edit false
            val reserved = 4 + HEADER * rows.count { it.purpose == null }
            if (reserved + HEADER + body.size > MAX_BYTES) return@edit false
            rows += Entry(purpose, now, id, body)
            true
        }
    }

    fun pending(purpose: Purpose): List<BatchId> =
        if (deletionPending()) emptyList()
        else edit { rows, _ -> rows.filter { it.purpose == purpose }.map { it.id } }

    // Look up only after checking the current grant, on the same writer, immediately before dispatch.
    fun body(purpose: Purpose, id: BatchId): ByteArray? =
        if (deletionPending()) null
        else edit { rows, _ -> rows.find { it.purpose == purpose && it.id == id }?.body }

    // A validation rejection has no remote record to forget.
    fun discard(purpose: Purpose, id: BatchId): Boolean =
        edit { rows, _ -> rows.removeAll { it.purpose == purpose && it.id == id } }

    fun clear(purpose: Purpose) {
        edit { rows, _ -> rows.removeAll { it.purpose == purpose } }
    }

    fun clearPending() {
        edit { rows, _ -> rows.removeAll { it.purpose != null } }
    }

    // Retire only acknowledged references. Never erase a newer send on a late reply.
    fun forget(ids: Set<BatchId>) {
        edit { rows, _ -> rows.removeAll { it.purpose == null && it.id in ids } }
    }

    fun sent(id: BatchId): Boolean = record(id, null)

    // Only for a confirmed dispatch on the single writer. Its body may expire during the call.
    fun accepted(id: BatchId): Boolean = record(id, id)

    private fun record(id: BatchId, admitted: BatchId?): Boolean = edit(admitted) { rows, now ->
        val index = rows.indexOfFirst { it.purpose != null && it.id == id }
        if (index >= 0) rows[index] = Entry(null, now, id, byteArrayOf())
        index >= 0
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
            val age = now - written
            // Fail closed on future payloads. Keep prior deletion references across a clock rollback.
            val keep = if (purpose == null) age < 30 else id == admitted || age in 0..6
            if (keep) rows += Entry(purpose, written, id, body)
        }
        return rows
    }

    private fun <T> edit(admitted: BatchId? = null, change: (MutableList<Entry>, Int) -> T): T {
        val now = day()
        require(now >= 0)
        val previous = file.read()
        val rows = decode(previous, now, admitted) ?: run {
            file.reportCorruptSnapshot()
            mutableListOf()
        }
        val result = change(rows, now)
        var bytes = 4 + rows.sumOf { HEADER + it.body.size }
        var pending = rows.count { it.purpose != null }
        while (pending > MAX_BATCHES || bytes > MAX_BYTES) {
            val first = rows.indexOfFirst { it.purpose != null }
            check(first >= 0)
            bytes -= HEADER + rows.removeAt(first).body.size
            pending--
        }
        val output = ByteBuffer.allocate(if (rows.isEmpty()) 0 else bytes)
        if (rows.isNotEmpty()) output.putInt(0)
        for (row in rows) {
            output.put((row.purpose?.let { it.ordinal + 1 } ?: 0).toByte())
            output.putInt(row.day).putLong(row.id.high).putLong(row.id.low)
            output.putInt(row.body.size).put(row.body)
        }
        if (rows.isNotEmpty()) output.putInt(0, checksum(output.array()))
        if (!previous.contentEquals(output.array())) file.replace(output.array())
        return result
    }
}
