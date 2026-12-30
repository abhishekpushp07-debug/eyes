package studio.engine.director

import studio.engine.phone.cameAway
import studio.engine.phone.changeAt
import studio.engine.phone.onPhoneAt
import studio.engine.phone.unreadAway
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.storyTime
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents

/** Rows that nobody waits for: a story fact, a change of phone and what came while the phone lay away. */
internal fun Playback.enqueuePassing(
    step: Step,
    item: Item,
): Boolean {
    when {
        step.world.hands.any { it.since == item.seq } -> enqueueHandOver(step, item)
        step.world.cameAway(item.seq) -> queue.add { if (item.seq > current.revealed) current = arrived(step) }
        item.silent -> queue.add { passSilently(item) }
        else -> return false
    }
    return true
}

/** A full stop in time. The old phone is read to its end, then the other one lies there locked. */
private fun Playback.enqueueHandOver(
    step: Step,
    change: Item,
) {
    turnedAt = change.storyTime ?: turnedAt
    enqueueLastRing()
    // A phone that nobody took up yet cannot be laid down.
    queue.add { midLock = current.locked && previous != null }
    var waited = ZERO_MS
    queue.add {
        if (previous == null) return@add
        current = current.copy(mode = DirectorMode.HOLDING)
        fixedWait(profile.endHoldMs)
        waited = waitMs
    }
    queue.add {
        val row = previous ?: return@add
        paidHoldMs = profile.endHoldMs
        readScene()
        fixed = false
        val last = pacing.scale((reading(row) - profile.endHoldMs).coerceAtLeast(ZERO_MS), current.pace)
        waitMs = maxOf(waitMs, last, pacing.scale(readingMeanwhile(step, row), current.pace) - waited)
    }
    queue.add {
        leave(RevealedWorld(step.world, change.seq, pack))
        layDown(step, change)
    }
}

/** A call and a stretch in real time belong to their phone. On the next one nobody sees or hears them. */
private fun Playback.leave(view: RevealedWorld) {
    here = view.onPhoneAt(view.revealed)
    val (old, new) = view.changeAt(view.revealed) ?: return
    calls.layDown()
    clocks.handOver(old, new)
}

private fun Playback.reading(row: Item): Long {
    val text = ((row as? Item.Bubble)?.body as? Body.Text)?.text
    return text?.let(pacing::readingFor) ?: readingAfter(row)
}

/** After the [last] row in the story only that came which had waited on this phone. What is still unread needs its time. */
private fun Playback.readingMeanwhile(
    step: Step,
    last: Item,
): Long {
    val waiting = RevealedWorld(step.world, current.revealed, pack).unreadAway(last.seq, read)
    return waiting.values.sumOf { rows -> rows.sumOf(::reading) }
}

/**
 * The new phone and everything on it appear in one frame. Only an unlock goes on from here. What rang on somebody else's
 * phone while it was examined stays on that phone.
 */
private fun Playback.layDown(
    step: Step,
    change: Item,
) {
    target = null
    midLock = true
    calls.hush()
    progress.hold = ZERO_MS
    paidHoldMs = ZERO_MS
    previous = change
    current = current.copy(revealed = maxOf(current.revealed, change.seq))
    current =
        arrived(step).copy(
            locked = true,
            focus = null,
            notices = current.notices.removingAll { it.seq?.let(examined) == true },
            mode = DirectorMode.IDLE,
            lockText = null,
            scene = null,
            nudge = null,
            readUntilMs = ZERO_MS,
            threadBeats = null,
            call = calls.state,
            callScript = calls.script,
        )
}

/** Closed while the new phone lay there locked. It still does, with all that came. */
internal fun Playback.restoreHandOver(step: Step) {
    if (!current.locked || current.lockText != null || current.ending != null) return
    val change = step.world.lastChange(current.revealed) ?: return
    if ((change.seq.inc()..current.revealed).all(step.world::cameAway)) queue.add { layDown(step, change) }
}

/** The next row is timed against the change, not against the last hour on the old phone. */
internal fun World.lastChange(revealed: Int): Item? =
    hands
        .lastOrNull { it.since <= revealed }
        ?.let { Item.Pill(it.since, it.at, SysEvent(StoryEvents.HANDOVER, emptyMap())) }

/** The next rows up to the first one that was not there before. No cue, no typing, no notice for any of them. */
private fun Playback.arrived(step: Step): DirectorState {
    var last = current.revealed
    for (event in step.emits) {
        if (event !is Emit.ItemAdded || event.item.seq <= last) continue
        if (!step.world.cameAway(event.item.seq)) break
        settle(event.context, event.item)
        last = event.item.seq
    }
    return current.copy(
        revealed = last,
        typing = dots.active,
        presence = presence.states,
        receipts = receipts.states,
    )
}

/** It happened a while ago: nobody is online any more because of it, and what was sent has long been delivered. */
internal fun Playback.settle(
    context: Ctx,
    item: Item,
) {
    dots.reveal(context, item)
    presence.reveal(context, item, Pace.INSTANT)
    receipts.reveal(context, item, Pace.INSTANT)
    receipts.elapse(ZERO_MS)
    if (context is OpContext.InThread && item.seq > (read[context.id] ?: NOT_READ)) owe(context, item)
}

private const val NOT_READ = 0
