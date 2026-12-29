package studio.apps.files.archive

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import studio.engine.session.ScrollAnchor
import studio.kernel.AssetId
import studio.kernel.StoryDate
import studio.script.model.ir.FileDef
import studio.script.model.ir.SeedEntry
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext

/** One row of the list, exactly as it is drawn. Archived messages have negative numbers, so a heading takes the inverse. */
internal sealed interface BookRow {
    val key: Long

    class Day(
        val date: StoryDate,
        first: SeedEntry,
    ) : BookRow {
        override val key = first.seq.inv()
    }

    /** Lines count messages from one, the way a search names them. */
    class Message(
        val entry: SeedEntry,
        val line: Int,
    ) : BookRow {
        override val key get() = entry.seq
    }
}

/** A month the reader can jump to, and the row of its first day. */
internal class BookMonth(
    val date: StoryDate,
    val row: Int,
) {
    /** A story date reads "3 Mar 2024". Without its day it names the month. */
    val label = date.format().substringAfter(' ')
}

/** An old conversation, ready to draw. It holds only what the reader may see and never changes. */
internal class ArchiveBook(
    days: List<ArchiveDay<StoryDate, SeedEntry>>,
    alive: () -> Unit = {},
) {
    val rows: List<BookRow>
    val months: List<BookMonth>
    private val messages: List<Int>
    val lines: List<String> = days.flatMap { day -> day.messages.map { it.text } }

    init {
        val rows = mutableListOf<BookRow>()
        val months = mutableListOf<BookMonth>()
        val messages = mutableListOf<Int>()
        for (day in days) {
            alive()
            val open = months.lastOrNull()?.date
            if (open?.year != day.date.year || open.month != day.date.month) months.add(BookMonth(day.date, rows.size))
            rows.add(BookRow.Day(day.date, day.messages.first()))
            for (entry in day.messages) {
                messages.add(rows.size)
                rows.add(BookRow.Message(entry, messages.size))
            }
        }
        this.rows = rows
        this.months = months
        this.messages = messages
    }

    fun row(line: Int): Int? = messages.getOrNull(line.dec())

    /** The first message at or below [row]. */
    fun line(row: Int): Int = messages.binarySearch(row).let { if (it < FIRST) it.inv() else it }.inc()

    fun entry(seq: Long): SeedEntry? = find(seq)?.let { (rows[it] as BookRow.Message).entry }

    private fun find(seq: Long): Int? = messages.getOrNull(messages.binarySearchBy(seq) { rows[it].key })

    /** The index of the month the strip marks while [row] is the first one on the screen. */
    fun month(row: Int): Int = months.indexOfLast { it.row <= row }.coerceAtLeast(FIRST)

    /** Where the reader stands. A date line belongs to the message below it. */
    fun place(
        row: Int,
        offset: Int,
    ): ScrollAnchor? =
        when (val shown = rows.getOrNull(row)) {
            is BookRow.Message -> ScrollAnchor(shown.key.toInt(), offset)
            is BookRow.Day -> ScrollAnchor(shown.key.inv().toInt(), FIRST)
            null -> null
        }

    /** The row to open at: the page read last, or the first one like any book. The day stays above its first message. */
    fun row(place: ScrollAnchor?): Int {
        if (place == null) return FIRST
        val row = find(place.seq.toLong()) ?: return FIRST
        return if (place.offset == FIRST && rows[row.dec()] is BookRow.Day) row.dec() else row
    }
}

/** A book in the reader's hand, with its own search. Its place outlives the page, not the playback. */
internal class ArchiveReading(
    val archive: RevealedArchive,
    val book: ArchiveBook,
    background: CoroutineContext,
) {
    val search = BookSearch(book.lines, background)
    var place: ScrollAnchor? = null
}

/** The books of one playback. Each is bound once and only on [background]; whoever leaves before it is ready drops the work. */
internal class ArchiveShelf(
    private val background: CoroutineContext,
    private val bind: (FileDef, alive: () -> Unit) -> RevealedArchive?,
) {
    private val books = ConcurrentHashMap<AssetId, ArchiveReading>()

    fun ready(file: AssetId): ArchiveReading? = books[file]

    suspend fun open(file: FileDef): ArchiveReading? = withContext(background) { read(file) { ensureActive() } }

    /** For a caller that already works on the background, such as the search over all files. */
    fun read(
        file: FileDef,
        alive: () -> Unit = {},
    ): ArchiveReading? {
        books[file.id]?.let { return it }
        val bound = bind(file, alive) ?: return null
        val reading = ArchiveReading(bound, bound.book ?: return null, background)
        return books.putIfAbsent(file.id, reading) ?: reading
    }
}

/** Every playback has a shelf of its own, so a late book of the last one never lands in this one. */
internal class ArchiveShelves(
    private val make: () -> ArchiveShelf,
) {
    private var current: Pair<Long, ArchiveShelf>? = null

    fun of(playback: Long): ArchiveShelf {
        current?.takeIf { it.first == playback }?.let { return it.second }
        return make().also { current = playback to it }
    }
}

private const val FIRST = 0
