package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.StoryInstant
import studio.script.model.ir.RealtimeSpan

/** The minutes of an evening laid on real time. Without a [clock] it goes at the player's pace and only has an end. */
internal data class SpanRun(
    val from: StoryInstant,
    val until: StoryInstant,
    val clock: Countdown?,
) {
    /** One message can be several rows. The second does not begin the evening again. */
    fun opens(
        now: StoryInstant,
        end: StoryInstant,
    ): Boolean = from == now && until == end

    /** What is left until this minute. What is late comes at once, and what lies behind the end comes with the end. */
    fun leftUntil(at: StoryInstant): Countdown? {
        val minutes = until - from
        val passed = (at - from).coerceIn(NO_MINUTES, minutes)
        // Divided first, so that a broken cap cannot overflow.
        return clock?.let { it.endingAfter(it.totalMs / minutes * passed + it.totalMs % minutes * passed / minutes) }
    }
}

/** A row without a time of its own carries the minute before it. Only a later minute is a moment to keep. */
internal fun Playback.expect(
    ctx: Ctx,
    item: Item,
) {
    val at = item.storyTime?.takeIf { ctx !in archives } ?: return
    val before = ahead.lastOrNull()?.storyTime ?: storyNow
    if (before == null || at > before) ahead.add(item)
}

/** How long the next moment is away. Null when nothing has to be on time. */
private fun Playback.momentMs(): Long? {
    val at = ahead.firstOrNull()?.storyTime
    val span = clocks.span
    if (at == null || span == null || !clocks.keepsTime) return null
    return span.leftUntil(at)?.remaining(clocks.policy)
}

private fun Playback.momentOf(item: Item): Long? = if (ahead.firstOrNull() === item) momentMs() else null

/** Inside a stretch a row arrives when it is due, wherever he is. Only a ringing call will wait for him here (P64.09). */
internal fun Playback.comesAnyway(item: Item): Boolean {
    val end = clocks.span?.until ?: return false
    return clocks.keepsTime && (item.storyTime ?: end) <= end
}

/** A row that stopped for his eyes goes on by itself as soon as real time is back. */
internal fun Playback.comeAnyway() {
    val item = watching?.item ?: return
    if (current.mode != DirectorMode.WAITING_FOCUS || !comesAnyway(item)) return
    nudgeIn = null
    waitMs = momentOf(item) ?: ZERO_MS
    current = current.copy(mode = DirectorMode.REVEALING, nudge = null)
}

/** Typing, gaps and holds are cut to fit: no wait may push the next moment. */
internal fun Playback.fitted(ms: Long): Long = minOf(ms, momentMs() ?: ms)

internal fun Playback.passed(
    ctx: Ctx,
    item: Item,
) {
    if (ctx !in archives) item.storyTime?.let { storyNow = it }
}

/** A stretch opens when its first row stands on the screen, so that it never starts without the player. */
internal fun Playback.passMoment(event: Emit.ItemAdded) {
    if (ahead.firstOrNull() === event.item) ahead.removeFirst()
    passed(event.context, event.item)
    val now = storyNow ?: return
    clocks.span = clocks.span?.takeIf { now < it.until }
    val stretch = event.pc?.let { RealtimeSpan.at(pack, it) }
    val until = stretch?.endAfter(now)
    if (until == null || current.pace == Pace.INSTANT || clocks.span?.opens(now, until) == true) return
    clocks.span = SpanRun(now, until, stretch.capMs?.let { Countdown(it) })
}

/** Neither pace nor hurry moves anything in real time. */
internal val Playback.rhythm: Pace get() = if (clocks.keepsTime) Pace.NORMAL else current.pace

internal fun Playback.enqueueDelay(
    ctx: Ctx,
    item: Item,
    reply: ProofReply?,
) {
    queue.add {
        val gap = { gapBefore(ctx, item, reply) }
        rewait = gap
        waitMs = gap()
        val timed = item.storyTime != null && ctx !in archives
        current =
            current.copy(
                mode = DirectorMode.REVEALING,
                clockWaitUntilMs = if (timed) clockWaitDeadline() else null,
            )
    }
    queue.add {
        val typed = pacing.scale(dots.begin(ctx, item), rhythm, typing = true)
        // Dots that run up to a moment last until it, however long that has become.
        val typing = { momentOf(item) ?: typed }
        rewait = typing
        waitMs = typing()
        typingMs = waitMs
        dots.active[ctx]?.let { receipts.typing(ctx, it.contact) }
        current = current.copy(typing = dots.active, receipts = receipts.states, clockWaitUntilMs = null)
    }
}

private fun Playback.gapBefore(
    ctx: Ctx,
    item: Item,
    reply: ProofReply?,
): Long {
    val moment = momentOf(item)
    val gap =
        when {
            item is Item.Bubble && item.from == player -> {
                ZERO_MS
            }

            moment != null -> {
                moment - dots.duration(ctx, item)
            }

            // The phone has waited already, for the end of a sentence or of a whole call.
            calls.hasWaited(ctx, item) -> {
                ZERO_MS
            }

            calls.freed -> {
                pacing.scale(AFTER_CALL_MS, rhythm)
            }

            else -> {
                val ordinary = pacing.gapBefore(item, previous, rhythm)
                reply?.delay(ordinary, rhythm, pacing) ?: ordinary
            }
        }
    return fitted(gap.coerceAtLeast(pacing.scale(unreadMs, rhythm)))
}

private const val NO_MINUTES = 0L
