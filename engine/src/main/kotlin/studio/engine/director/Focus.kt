package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.world.Ctx
import studio.script.model.ir.OpContext

internal fun Playback.changeFocus(ctx: Ctx?) {
    val resumed = ctx != null && target == ctx && current.mode == DirectorMode.WAITING_FOCUS
    if (!resumed && ctx != null && ctx != OpContext.InScene && current.scene != null) return leaveTheRoom(ctx)
    interrupt()
    val before = current.focus
    if (resumed) nudgeIn = null
    current =
        current.copy(
            focus = ctx,
            readUntilMs = ctx?.let(::readUntil) ?: current.readUntilMs,
            nudge = current.nudge.takeUnless { resumed },
            mode = if (resumed) DirectorMode.REVEALING else current.mode,
            notices = current.notices.clearing(ctx),
            scene = current.scene.takeIf { ctx == null || ctx == OpContext.InScene },
        )
    answer(before, ctx)
    composerFocusChanged()
    checkAttention()
}

/** He leaves the room for his phone. It stands until he is back, and nothing in it goes on without him. */
private fun Playback.leaveTheRoom(ctx: Ctx) {
    if (roams && current.mode == DirectorMode.IDLE) current = current.copy(focus = ctx)
}

internal fun Playback.requireFocus(
    ctx: Ctx,
    notice: Notice,
) {
    target = ctx
    if (current.focus == ctx) return
    if (current.mode != DirectorMode.WAITING_FOCUS) nudgeIn = patienceMs(ctx)
    val notices = if (notice in current.notices) current.notices else current.notices.adding(notice)
    current = current.copy(mode = DirectorMode.WAITING_FOCUS, notices = notices, typing = dots.active)
}

internal fun Playback.attend(event: Emit.ItemAdded) {
    val (ctx, item) = event
    target = null
    watching = event
    if (phone(event)) return
    val attention = attention(event)
    if (attention.scene != null) {
        current = current.copy(scene = attention.scene, focus = ctx, locked = false)
    } else if (attention.notify && restoredDraft != item.seq) {
        val notice = title.notice(ctx, item)
        if (attention.waitForFocus && !comesAnyway(item)) {
            dots.finishAutomatic(ctx)
            requireFocus(ctx, notice)
        } else if (notice !in current.notices) {
            current = current.copy(notices = current.notices.adding(notice))
        }
    }
}

internal fun Playback.attention(event: Emit.ItemAdded): Attention =
    title.attention(event.context, event.item, current.focus, current.scene, examined(event.item.seq))

private fun Playback.checkAttention() {
    val event = watching ?: return
    if (current.mode == DirectorMode.WAITING_FOCUS || phone(event)) return
    val (ctx, item) = event
    val attention = attention(event)
    if (attention.waitForFocus && !comesAnyway(item)) requireFocus(ctx, title.notice(ctx, item))
    if (attention.scene != null) current = current.copy(scene = attention.scene, focus = ctx, locked = false)
}

internal fun Playback.nextWait(): Long =
    if (current.mode == DirectorMode.WAITING_FOCUS) {
        nudgeIn ?: Long.MAX_VALUE
    } else {
        waitMs.takeIf { it > ZERO_MS && !unseenScene } ?: Long.MAX_VALUE
    }

internal fun Playback.elapseNudge(duration: Long) {
    val remaining = nudgeIn ?: return
    if (remaining > duration) {
        nudgeIn = remaining - duration
    } else {
        nudgeIn = null
        target?.let { nudge(it) }
    }
}
