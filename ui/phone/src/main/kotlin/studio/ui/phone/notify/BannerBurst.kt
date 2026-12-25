package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.Split

private const val CADENCE_MS = 350L
private const val FINAL_HOLD_MS = 2_000L
private const val EMPTY_DURATION_MS = 0L
private const val VISIBLE_ROWS = 3
private const val TOP = 0
private const val FULL = 1f
private const val SHRINK = 0.04f
private val quotes = Regex("\"([^\"]+)\"")

@Immutable
internal data class BurstLine(
    val index: Int,
    val text: String,
    val scale: Float,
    val label: String? = null,
)

internal class BannerBurst(
    private val lines: List<String>,
    private val labels: Map<Int, String> = emptyMap(),
) {
    constructor(text: String) : this(
        Split.outsideQuotes(text).value.flatMap { part ->
            quotes.findAll(part).map { it.groupValues.last() }.filterNot { it.isBlank() }
        },
    )

    val collapseAtMs: Long
        get() = if (lines.isEmpty()) EMPTY_DURATION_MS else lines.lastIndex * CADENCE_MS + FINAL_HOLD_MS

    fun nextAtMs(newest: Int): Long = if (newest == lines.lastIndex) collapseAtMs else newest.inc() * CADENCE_MS

    fun visible(elapsedMs: Long): PersistentList<BurstLine> {
        if (elapsedMs < TOP || elapsedMs >= collapseAtMs) return persistentListOf()
        val newest = arrivalsThrough(elapsedMs).dec()
        return List(minOf(VISIBLE_ROWS, newest.inc())) { depth ->
            val index = newest - depth
            BurstLine(index, lines[index], FULL - SHRINK * depth, labels[index])
        }.toPersistentList()
    }

    /** Count only newly crossed arrival boundaries, including frame skips. */
    fun ticks(
        previousMs: Long,
        elapsedMs: Long,
    ): Int = (arrivalsThrough(elapsedMs) - arrivalsThrough(previousMs)).coerceAtLeast(TOP)

    private fun arrivalsThrough(ms: Long): Int =
        when {
            ms < TOP -> TOP
            ms >= collapseAtMs -> lines.size
            else -> (ms / CADENCE_MS).toInt().inc().coerceAtMost(lines.size)
        }
}

/** A batch shares the director's occurrence order but never enters the four-second single-banner queue. */
internal data class BurstFrame(
    val sequence: Int,
    val lines: PersistentList<BurstLine>,
)

internal class BurstPlayback(
    private var through: Int = Int.MIN_VALUE,
) {
    private var current: BannerBurst? = null
    private var start = Long.MIN_VALUE
    var deadlineMs: Long? = null
        private set

    fun advance(
        selection: NoticeSelection<NoticeTarget>,
        window: BannerWindow,
        now: Long,
        dismissed: Set<Long> = emptySet(),
    ): BurstFrame? {
        deadlineMs = null
        if (selection.locked || !window.foreground) {
            through = maxOf(through, selection.batches.maxOrNull() ?: through)
            current = null
            return null
        }
        if (through.toLong() in dismissed) current = null
        frameAt(now)?.let { return it }
        current = null
        return if (window.openingApp) null else startNext(selection, now, dismissed)
    }

    private fun startNext(
        selection: NoticeSelection<NoticeTarget>,
        now: Long,
        dismissed: Set<Long>,
    ): BurstFrame? {
        // The revealed prefix retains pending batches while the current stack holds its last line.
        for (sequence in selection.batches.filter { it > through }.sorted()) {
            through = sequence
            if (sequence.toLong() in dismissed) continue
            current = selection.burst(sequence)
            start = now
            frameAt(now)?.let { return it }
            current = null
        }
        return null
    }

    private fun frameAt(now: Long): BurstFrame? {
        val burst = current ?: return null
        val lines = burst.visible(now - start)
        val newest = lines.firstOrNull() ?: return null
        deadlineMs = start + burst.nextAtMs(newest.index)
        return BurstFrame(through, lines)
    }
}

private fun NoticeSelection<NoticeTarget>.burst(sequence: Int): BannerBurst {
    val rows = notices.filter { it.sourceSequence == sequence && it.context != focus }
    val labels =
        rows
            .mapIndexedNotNull { index, row ->
                if (row.context is NoticeTarget.DismissBurst) index to row.sender else null
            }.toMap()
    return BannerBurst(rows.map { it.preview }, labels)
}

internal val Arrival<*>.sourceSequence: Int get() = (seq shr Int.SIZE_BITS).toInt()
