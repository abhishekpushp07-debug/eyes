package studio.apps.chat.live

import studio.apps.chat.timeline.TimelinePosition
import java.nio.ByteBuffer
import java.util.Locale

// The host maps the effective tier. Chat does not depend on :platform.
internal enum class HistoryPages(val rows: Int) {
    Lite(24),
    Floor(48),
    Mid(72),
    Reference(96),
}

/** One serialized owner. Trim before changing the revealed, append-only history. */
internal class HistoryWindow<R : Any>(tier: HistoryPages) {
    private val page = tier.rows
    private val rows = ArrayDeque<R>()
    private var start = 0
    private var revision = 0L
    val capacity: Int = 2 * page
    val size: Int get() = rows.size
    var preview: String? = null
        private set

    // The timeline is newest first. Rebuilt history and search use oldest-first ordinals.
    operator fun get(index: Int): R = rows[rows.lastIndex - index]

    fun ordinalAt(index: Int): Int {
        require(index in rows.indices)
        return start + (rows.lastIndex - index)
    }

    /**
     * Pass ordinalAt(firstVisible) before paging, or a search hit on a direct jump.
     * Read only the requested interval (start, count) from the same immutable snapshot.
     * A missing page invalidates the window. The host can retry from the previous anchor.
     */
    fun focus(
        total: Int,
        ordinal: Int,
        offsetPx: Int,
        read: (Int, Int) -> List<R>,
    ): TimelinePosition? {
        if (ordinal !in 0 until total) return null
        val request = ++revision
        preview = null
        // Shift at half-page boundaries so the anchor always has neighbours on both sides.
        val block = ordinal / page + if (ordinal % page >= page / 2) 1 else 0
        val first = ((block - 1) * page).coerceIn(0, (total - capacity).coerceAtLeast(0))
        val end = first + minOf(capacity, total - first)
        while (rows.isNotEmpty() && start < first) {
            rows.removeFirst()
            start++
        }
        while (rows.isNotEmpty() && start + size > end) rows.removeLast()
        if (rows.isEmpty()) start = first
        var complete = false
        try {
            while (start > first || start + size < end) {
                val prepend = start > first
                val count = minOf(page, if (prepend) start - first else end - start - size)
                val from = if (prepend) start - count else start + size
                val batch = read(from, count)
                // A serialized read may synchronously trim, close or focus a replacement.
                if (request != revision || batch.size != count) return null
                rows.addAll(if (prepend) 0 else size, batch)
                if (prepend) start = from
            }
            complete = true
            return TimelinePosition(end - 1 - ordinal, offsetPx.coerceAtLeast(0))
        } finally {
            if (!complete && request == revision) rows.clear()
        }
    }

    /** Capture the visible ordinal and offset before pressure releases the pages. */
    fun trim() {
        revision++
        rows.clear()
    }

    fun close(lastPreview: String?) {
        trim()
        preview = lastPreview
    }
}

internal data class HistoryHit(val thread: Int, val ordinal: Int)

internal data class HistoryText(val hit: HistoryHit, val text: String)

/** Stream only revealed text. The retained index has one UTF-8 spelling per token and pairs of Int positions. */
internal class SeasonIndex {
    private var packed: ByteArray? = null
    private var revision = 0L
    private var buildLimit = MAX_BYTES
    fun bytes(): Long = packed?.size?.toLong() ?: 0L

    fun trim(toBytes: Long) {
        buildLimit = minOf(buildLimit, toBytes)
        if (bytes() > toBytes) packed = null
    }

    /** On overflow or failure, never serve partial results or positions from an earlier generation. */
    fun rebuild(input: Sequence<HistoryText>): Boolean {
        val request = ++revision
        buildLimit = MAX_BYTES
        packed = null
        val positions = linkedMapOf<String, MutableList<HistoryHit>>()
        var size = 0L
        for ((hit, text) in input) {
            if (request != revision || size > buildLimit) return false
            require(hit.thread >= 0 && hit.ordinal >= 0)
            for (match in TOKEN.findAll(text.lowercase(Locale.ROOT))) {
                val token = match.value
                val hits = positions.getOrPut(token) {
                    size += 8L + token.toByteArray().size
                    mutableListOf()
                }
                if (hits.lastOrNull() == hit) continue
                size += 8L
                if (size > buildLimit) return false
                hits.add(hit)
            }
        }
        // Even the final hasNext() can trim or replace this build.
        if (request != revision || size > buildLimit) return false
        val data = ByteBuffer.allocate(size.toInt())
        for ((word, hits) in positions) {
            val spelling = word.toByteArray()
            data.putInt(spelling.size).put(spelling).putInt(hits.size)
            for (hit in hits) data.putInt(hit.thread).putInt(hit.ordinal)
        }
        packed = data.array()
        return true
    }

    /** Discard streamed hits on false. The index was unavailable or changed during delivery. */
    fun find(token: String, emit: (HistoryHit) -> Unit): Boolean {
        val snapshot = packed ?: return false
        val data = ByteBuffer.wrap(snapshot)
        val word = token.lowercase(Locale.ROOT).toByteArray()
        while (data.hasRemaining()) {
            val length = data.int
            val start = data.position()
            data.position(start + length)
            val count = data.int
            if (word.size == length && word.indices.all { word[it] == data.get(start + it) }) {
                repeat(count) {
                    emit(HistoryHit(data.int, data.int))
                    if (packed !== snapshot) return false
                }
                return true
            }
            data.position(data.position() + 8 * count)
        }
        return true
    }

    private companion object {
        const val MAX_BYTES = 2_999_936L
        val TOKEN = Regex("[\\p{L}\\p{M}\\p{N}]+")
    }
}
