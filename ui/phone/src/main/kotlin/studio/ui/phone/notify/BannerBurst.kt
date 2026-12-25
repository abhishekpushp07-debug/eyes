package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.Split

private const val CADENCE_MS = 350L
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
)

internal class BannerBurst(
    private val lines: List<String>,
) {
    constructor(text: String) : this(
        Split.outsideQuotes(text).value.flatMap { part ->
            quotes.findAll(part).map { it.groupValues.last() }.filterNot { it.isBlank() }
        },
    )

    val collapseAtMs: Long get() = lines.size * CADENCE_MS

    fun visible(elapsedMs: Long): PersistentList<BurstLine> {
        if (elapsedMs < TOP || elapsedMs >= collapseAtMs) return persistentListOf()
        val newest = (elapsedMs / CADENCE_MS).toInt()
        return List(minOf(VISIBLE_ROWS, newest.inc())) { depth ->
            val index = newest - depth
            BurstLine(index, lines[index], FULL - SHRINK * depth)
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
            else -> (ms / CADENCE_MS).toInt().inc()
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
    ): BurstFrame? {
        deadlineMs = null
        val latest = selection.batches.maxOrNull() ?: return null
        if (selection.locked || !window.foreground) {
            through = latest
            current = null
        } else if (latest > through && !window.openingApp) {
            through = latest
            val rows = selection.notices.filter { it.sourceSequence == latest && it.context != selection.focus }
            current = BannerBurst(rows.map { it.preview })
            start = now
        }
        val burst = current ?: return null
        val lines = burst.visible(now - start)
        if (lines.isEmpty()) {
            current = null
            return null
        }
        deadlineMs = start + lines.first().index.inc() * CADENCE_MS
        return BurstFrame(through, lines)
    }
}

internal val Arrival<*>.sourceSequence: Int get() = (seq shr Int.SIZE_BITS).toInt()
