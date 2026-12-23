package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.world.Ctx
import studio.script.model.ir.OpContext

internal fun Playback.changeFocus(ctx: Ctx?) {
    interrupt()
    val resumed = ctx != null && target == ctx && current.mode == DirectorMode.WAITING_FOCUS
    current =
        current.copy(
            focus = ctx,
            mode = if (resumed) DirectorMode.REVEALING else current.mode,
            notices = current.notices.clearing(ctx),
            scene = current.scene.takeIf { ctx == OpContext.InScene },
        )
    composerFocusChanged()
}

internal fun Playback.requireFocus(
    ctx: Ctx,
    notice: Notice,
) {
    target = ctx
    if (current.focus == ctx) return
    val notices = if (notice in current.notices) current.notices else current.notices.adding(notice)
    current = current.copy(mode = DirectorMode.WAITING_FOCUS, notices = notices)
}

internal fun Playback.attend(event: Emit.ItemAdded) {
    val (ctx, item) = event
    target = null
    val attention = title.attention(ctx, item, current.focus)
    if (attention.scene != null) {
        current = current.copy(scene = attention.scene, focus = ctx)
    } else if (attention.notify) {
        val notice = title.notice(ctx, item)
        if (attention.waitForFocus) {
            requireFocus(ctx, notice)
        } else {
            current = current.copy(notices = current.notices.adding(notice))
        }
    }
}
