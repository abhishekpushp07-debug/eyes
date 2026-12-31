package studio.engine.director

import studio.engine.query.callRoles
import studio.engine.session.CallState
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.CallRole
import studio.script.model.story.StoryEvents

private const val RING_MS = 3_000L
private const val TWO_RINGS_MS = 2 * RING_MS
private const val SIX_RINGS_MS = 6 * RING_MS
private const val LAPSE_MS = 4_000L
private const val CLOSED_MS = 1_800L

/** Together with the closed line two seconds, however many minutes the call took in the story. */
internal const val AFTER_CALL_MS = 200L

private fun Playback.showCall() {
    current = current.copy(call = calls.state, callScript = calls.script, callPiece = calls.piece)
}

/** What has to pass on the phone before this row may come. An episode without calls never notices. */
internal fun Playback.enqueueCall(event: Emit.ItemAdded) {
    if (!calls.book.speaks) return
    val waitsForHim = calls.book.onTheLine(event.context) != null && !calls.isCall(event.context, event.item)
    enqueueRing {
        event.pc != null && !calls.asksHim(event) && (calls.state is CallState.Dialing || !waitsForHim)
    }
    // Nobody else takes a call on his phone, also when there is nothing to hear.
    queue.add { if (calls.asksHim(event)) calls.line?.let { reach(it, event.item) } }
    queue.add {
        val lapse = pacing.scale(LAPSE_MS, rhythm)
        if (calls.lapse(event.context, event.item, lapse)) waitMs = lapse
        showCall()
    }
    // Whoever has to be answered first says nothing yet.
    enqueueWords { if (calls.state is CallState.Ringing) ZERO_MS else calls.speech.before(event, rhythm) }
}

/** On the ringing screen his own answer is there with the tap. Every other row takes its time. */
internal fun Playback.enqueueArrival(
    event: Emit.ItemAdded,
    reply: ProofReply?,
) {
    if (calls.role == null || !calls.isAnswer(event.item, event.pc)) enqueueDelay(event.context, event.item, reply)
}

/** Nothing goes on before the sentence on the screen has been said. */
private fun Playback.enqueueWords(lasts: () -> Long) {
    queue.add {
        rewait = lasts
        waitMs = lasts()
        if (waitMs > ZERO_MS) current = current.copy(mode = DirectorMode.REVEALING)
    }
    queue.add { calls.speech.heard() }
}

/** Two whole rings at least. A tap, a faster pace or a row that is due does not hurry them, only a robot does. */
private fun Playback.enqueueRing(due: () -> Boolean) {
    var rings = false
    queue.add {
        rings = calls.waits && !calls.rung && due()
        if (!rings) return@add
        calls.rung = true
        calls.ringsOut = true
        current = current.copy(mode = DirectorMode.HOLDING)
        fixedWait(TWO_RINGS_MS, if (rhythm == Pace.INSTANT) Pace.INSTANT else Pace.NORMAL)
    }
    queue.add { if (rings) endFixed(paidMs = TWO_RINGS_MS) }
}

/** The phone changes hands. What still rings on it rings out, and the next phone is silent. */
internal fun Playback.enqueueRingEnd(item: Item) {
    if ((item as? Item.Pill)?.event?.kind == StoryEvents.HANDOVER) enqueueLastRing()
}

/** An episode, or the time with one phone, may end with a ring. It is heard, and then the phone goes dark. */
internal fun Playback.enqueueLastRing() {
    if (!calls.book.speaks) return
    enqueueRing { true }
    enqueueWords { calls.speech.owed() }
    queue.add {
        calls.hush()
        showCall()
    }
}

/** A question or a line of his own waits until she has finished. A phone that rings goes on ringing behind it. */
internal fun Playback.enqueueTurn(step: Step) {
    if (!calls.book.speaks || step.block == Block.Faulted || step.block == Block.Ended) return
    val pc = step.world.cursor.pc
    if (step.block == Block.NeedsSend) {
        enqueueRing { calls.state is CallState.Dialing }
        queue.add {
            calls.ringIn(step.world.context, pc)
            showCall()
        }
    }
    val behind = step.asksBehindTheRing(this)
    enqueueWords { calls.speech.owed() }
    queue.add {
        calls.rung = true
        calls.speech.reach(pc)
        calls.asksBehindTheRing = behind
        showCall()
    }
}

/** What he is asked on the line, and it has nothing to do with the ring. */
internal fun Step.asksBehindTheRing(on: Playback): Boolean {
    val asked = (block as? Block.NeedsChoice)?.interaction ?: return false
    val place = world.pending.attempt(asked).context
    return on.calls.book.onTheLine(place) != null && on.pack.callRoles(asked).isEmpty()
}

/** The line that has just been closed stays for a moment. Then the phone is free, and he is where he was. */
internal fun Playback.enqueueHangUp() {
    if (!calls.book.speaks) return
    var closed = false
    queue.add {
        closed = calls.state is CallState.Ended
        if (closed) {
            current = current.copy(mode = DirectorMode.HOLDING)
            fixedWait(CLOSED_MS)
        }
    }
    queue.add {
        if (closed) {
            endFixed(paidMs = ZERO_MS)
            val back = calls.free(current.focus)
            showCall()
            current = current.copy(focus = back, notices = current.notices.clearing(back))
        }
    }
}

/** After a restore the closed line, or her last sentence, begins again. Whoever was on the line still is. */
internal fun Playback.resumeCall() {
    calls.speech.restart()
    if (calls.asksBehindTheRing && (current.focus == calls.line || clocks.seen)) calls.pickUp()
    when {
        current.lockText == null -> enqueueHangUp()
        calls.state is CallState.Ended -> calls.free(current.focus)
        else -> calls.hush()
    }
    showCall()
}

/** What he does with the phone in his hand counts at once, before the story says a word about it. */
internal fun Playback.decide(step: Step) {
    calls.role = null
    val closed = step.emits.firstNotNullOfOrNull { it as? Emit.Closed } ?: return
    val roles = pack.callRoles(closed.interaction)
    if (roles.isEmpty() || !calls.waits || step.emits.any { it is Emit.ItemAdded && rangSince(it.item) }) return
    val role =
        step.world.pending
            .attempt(closed.interaction)
            .settled
            ?.let(roles::getOrNull)
    calls.role = role
    if (role != CallRole.Answer) {
        calls.refuse()
    } else if (calls.pickUp()) {
        openLine()
    }
    showCall()
}

/** After a restore his answer is told again. What has rung behind it is another call, and he has not decided about that. */
private fun Playback.rangSince(item: Item): Boolean =
    item.seq <= current.revealed && (item as? Item.Pill)?.event?.kind in setOf(CALL_INCOMING, CALL_DIALING)

private fun Playback.openLine() {
    calls.comes(current.focus, calls.line)
    current = current.copy(focus = calls.line)
}

/** A call stands over the lock screen. It can be taken there, left and come back to, and the phone stays locked. */
internal fun Playback.overTheLock(ctx: Ctx?): Boolean =
    calls.line.let {
        it != null &&
            (it == ctx || it == current.focus)
    }

/** The ring is on the screen, over whatever is open. A question about it needs no other place. */
internal fun Playback.asksAboutTheRing(
    interaction: Int?,
    ctx: Ctx,
): Boolean =
    interaction != null && calls.waits &&
        (calls.book.onTheLine(ctx) != null || pack.callRoles(interaction).isNotEmpty())

/** To open the line of a ringing phone is to take the call, unless the story asks him what to do with it. */
internal fun Playback.answer(
    before: Ctx?,
    ctx: Ctx?,
) {
    calls.comes(before, ctx)
    val decided = current.mode != DirectorMode.IDLE || calls.asksBehindTheRing
    val taken = ctx != null && ctx == calls.line && decided && calls.pickUp()
    if (!taken) return
    if (fixed) endFixed(paidMs = ZERO_MS)
    waitMs = calls.speech.pause(watching?.pc, rhythm)
    showCall()
}

/** A call has a place of its own over everything else. True when it has taken care of this row. */
internal fun Playback.phone(event: Emit.ItemAdded): Boolean {
    if (!calls.book.speaks) return false
    val (ctx, item) = event
    val hand = calls.book.byHand(event.pc, ctx)
    when {
        hand != null -> {
            reach(hand, item)
        }

        calls.isCall(ctx, item) -> {
            tellMissed(ctx, item)
        }

        calls.isAnswer(item, event.pc) -> {
            return true
        }

        calls.book.onTheLine(ctx) != null -> {
            calls.ringIn(ctx, event.pc)
            showCall()
            reach(ctx, item)
        }

        else -> {
            if (event.pc != null && !calls.isStray(ctx, item)) calls.hush()
            showCall()
            return false
        }
    }
    return true
}

/** He can see that he was called, wherever he is. Nothing waits for him to look. */
private fun Playback.tellMissed(
    ctx: Ctx,
    item: Item,
) {
    if ((item as? Item.Pill)?.event?.kind != CALL_MISSED || current.focus == ctx) return
    val notice = title.notice(ctx, item)
    if (notice !in current.notices) current = current.copy(notices = current.notices.adding(notice))
}

/** Inside a stretch only a ringing phone may wait for him. */
private fun Playback.reach(
    line: Ctx,
    item: Item,
) {
    val rings = calls.state is CallState.Ringing
    if (current.focus == line) return answer(before = line, line)
    if (rings || !comesAnyway(item)) requireFocus(line, title.inputNotice(line))
}

/** After six rings the phone gives up the screen and goes on in the status bar. */
internal fun Playback.patienceMs(ctx: Ctx): Long {
    val rings = calls.state is CallState.Ringing && calls.book.onTheLine(ctx) != null
    return if (rings) SIX_RINGS_MS else profile.nudgeMs
}
