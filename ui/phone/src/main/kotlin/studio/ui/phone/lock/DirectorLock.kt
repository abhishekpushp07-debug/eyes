package studio.ui.phone.lock

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.world.Ctx
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter

/** The first incoming time is public on the lock. No unrevealed item is read to obtain it. */
internal fun DirectorState.opening(
    view: RevealedWorld,
    selection: NoticeSelection<NoticeTarget>,
): ColdOpen<NoticeTarget>? {
    if (!locked || ending != null || lockText != null || revealed != view.revealed) return null
    val minute = view.storyClock ?: view.nextTimed ?: return null
    val center = NotificationCenter<NoticeTarget>().advance(selection, START_MS)
    val first =
        center.lockStack
            .firstOrNull()
            ?.newest
            ?.context as? NoticeTarget.Open
    val nudged = first != null && nudge?.context == first.context
    return ColdOpen(minute, center.lockStack.toPersistentList(), nudged)
}

/** Revalidate a pressed row against the latest director state before unlocking or navigating. */
internal fun RevealLoop.tapLock(
    target: NoticeTarget,
    open: (Ctx) -> Unit,
    dismiss: (Long) -> Unit,
) {
    val current = state.value
    if (!current.locked || current.ending != null || current.mode == DirectorMode.PAUSED) return
    when (target) {
        is NoticeTarget.Open -> {
            val notice = current.notices.lastOrNull { it.context == target.context } ?: return
            unlock(notice)
            open(target.context)
        }

        is NoticeTarget.Reminder -> {
            dismiss(target.row.seq)
        }

        is NoticeTarget.External -> {
            dismiss(target.seq)
        }
    }
}

/** Start the UI sequence once, on the frame where the director completes its own end hold. */
internal fun DirectorState.beginEnding(
    nowMs: Long,
    sleep: SleepWake,
    sender: String,
): EndingStep<Unit>? {
    val end = ending ?: return null
    val line = Arrival(revealed.toLong(), Unit, sender, end.text)
    val timing = EndingTiming(nowMs, sleep.sleepMs, sleep.arrivalMs)
    return EpisodeEnding(line, timing).advance(nowMs)
}

internal fun EpisodeEnding<Unit>.advance(
    director: DirectorState,
    nowMs: Long,
): EndingStep<Unit> {
    if (stage == EndingStage.HELD && director.mode != DirectorMode.ENDED) return EndingStep(this)
    return advance(nowMs)
}

private const val START_MS = 0L

/** A scripted pause preserves the blocker and outstanding rows. The following scene stays hidden until unlock. */
internal fun DirectorState.midLock(
    view: RevealedWorld,
    center: NotificationCenter<NoticeTarget>,
): LockScreen<NoticeTarget>? {
    val text = lockText ?: return null
    if (!locked || ending != null || revealed != view.revealed) return null
    val minute = view.storyClock ?: return null
    return LockScreen(minute, center.lockStack, lockText = text)
}
