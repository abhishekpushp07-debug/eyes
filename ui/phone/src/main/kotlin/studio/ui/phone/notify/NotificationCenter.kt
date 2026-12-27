package studio.ui.phone.notify

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.shell.shadeGroups

private const val MIN_VISIBLE_MS = 1_200L
private const val TIMEOUT_MS = 4_000L

/** Only revealed, formatted text crosses this boundary. Sequence numbers are local to one session. */
@Immutable
@Suppress("LongParameterList") // One immutable projection for the lock, shade and leading pill.
internal data class Arrival<C : Any>(
    val seq: Long,
    val context: C,
    val sender: String,
    val preview: String,
    val glyph: String? = null,
    val yourTurn: Boolean = false,
)

@Immutable
internal data class NoticeGroup<C : Any>(
    val newest: Arrival<C>,
    val count: Int,
)

internal data class BadgeCounts(
    val apps: Map<AppId, Int> = emptyMap(),
    val threads: Map<ThreadId, Int> = emptyMap(),
)

/** Only the lock and single-banner queue require these presentation overrides. */
internal data class NoticePresentation(
    val batches: Set<Int> = emptySet(),
    val lockPreviews: Map<Long, String> = emptyMap(),
)

internal data class NoticeSelection<C : Any>(
    val notices: List<Arrival<C>>,
    val badges: BadgeCounts,
    val focus: C? = null,
    val locked: Boolean = false,
    val presentation: NoticePresentation = NoticePresentation(),
) {
    val batches: Set<Int> get() = presentation.batches

    fun lockGroup(rows: List<Arrival<C>>): NoticeGroup<C> {
        val row = rows.first()
        val retained = presentation.lockPreviews[row.seq]?.let { row.copy(preview = it) }
        return NoticeGroup(retained ?: row, rows.size)
    }
}

internal data class BannerWindow(
    val foreground: Boolean = true,
    val openingApp: Boolean = false,
    val accessibilityFocus: Long? = null,
    val dismissed: Long? = null,
)

internal data class BannerQueue(
    val seenThrough: Long = Long.MIN_VALUE,
    val active: Long? = null,
    val shownAtMs: Long = Long.MIN_VALUE,
    val pending: List<Long> = emptyList(),
    val timedOut: Long? = null,
) {
    fun deadlineMs(): Long? = active?.let { shownAtMs + if (pending.isEmpty()) TIMEOUT_MS else MIN_VISIBLE_MS }

    fun advance(
        through: Long,
        eligible: Set<Long>,
        window: BannerWindow,
        nowMs: Long,
    ): BannerQueue {
        val candidates = pending.filter { it in eligible } + eligible.filter { it > seenThrough }.sorted()
        val showing = active?.takeIf { it in eligible }
        val next = copy(seenThrough = through, active = showing, pending = candidates)
        val deadline = next.deadlineMs()
        if (deadline != null && (showing == window.accessibilityFocus || nowMs < deadline)) return next
        if (window.openingApp) return next.copy(active = null, timedOut = null)
        // Only an eligible row that reached its deadline can still be tapped as it slides away.
        val exit = if (candidates.isEmpty()) showing ?: timedOut?.takeIf { it in eligible } else null
        return BannerQueue(through, candidates.firstOrNull(), nowMs, candidates.drop(FIRST), exit)
    }

    private companion object {
        const val FIRST = 1
    }
}

/** Fold once per selector change, gesture or deadline. Each collector sees only its own projection. */
internal data class NotificationCenter<C : Any>(
    val lockStack: List<NoticeGroup<C>> = emptyList(),
    val banner: Arrival<C>? = null,
    val badges: BadgeCounts = BadgeCounts(),
    val queue: BannerQueue = BannerQueue(),
) {
    fun advance(
        selection: NoticeSelection<C>,
        nowMs: Long,
        window: BannerWindow = BannerWindow(),
    ): NotificationCenter<C> {
        val groups = shadeGroups(selection.notices, selection.focus, { it.seq }, { it.context })
        val stack = groups.map(selection::lockGroup)
        val through = maxOf(queue.seenThrough, selection.notices.maxOfOrNull { it.seq } ?: Long.MIN_VALUE)
        val visible = groups.flatten().associateBy { it.seq }
        val next =
            if (selection.locked || !window.foreground) {
                BannerQueue(through)
            } else {
                val eligible = visible.keys.toMutableSet()
                eligible.removeAll { visible[it]?.yourTurn == true }
                if (selection.batches.isNotEmpty()) {
                    eligible.removeAll { (it shr Int.SIZE_BITS).toInt() in selection.batches }
                }
                window.dismissed?.let { eligible.remove(it) }
                queue.advance(through, eligible, window, nowMs)
            }
        return NotificationCenter(stack, next.active?.let { visible[it] }, selection.badges, next)
    }
}

internal class NoticeProjections<C : Any>(
    states: Flow<NotificationCenter<C>>,
) {
    val lockStack = states.map { it.lockStack }.distinctUntilChanged()
    val banner = states.map { it.banner }.distinctUntilChanged()
    val badges = states.map { it.badges }.distinctUntilChanged()
}
