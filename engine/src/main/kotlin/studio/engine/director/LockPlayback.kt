package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.vm.Emit
import studio.script.model.ir.OpContext

/** A restored lock has already played its cue. Only its remaining display time is due. */
internal fun Playback.enqueueLock(lock: Emit.Locked) {
    if (current.lockText == null || lock.endsEpisode != (current.ending != null)) {
        queue.add {
            current = current.copy(mode = DirectorMode.HOLDING)
            fixedWait(profile.endHoldMs)
        }
        queue.add { readScene() }
        queue.add { showLock(lock) }
    }
    if (lock.endsEpisode) {
        queue.add {
            current = current.copy(mode = DirectorMode.HOLDING)
            fixedWait(profile.minimumLockMs)
        }
        queue.add {
            fixed = false
            progress.hold = ZERO_MS
            current = current.copy(mode = DirectorMode.ENDED)
        }
    }
}

internal fun Playback.fixedWait(durationMs: Long) {
    progress.hold = pacing.scale(durationMs, current.pace)
    waitMs = (progress.hold - progress.offset).coerceAtLeast(ZERO_MS)
    progress.offset = ZERO_MS
    fixed = waitMs > ZERO_MS
}

private fun Playback.showLock(lock: Emit.Locked) {
    val state = lock.lockState()
    target = null
    midLock = !lock.endsEpisode
    progress.hold = ZERO_MS
    fixed = false
    current =
        current.copy(
            locked = state.locked,
            focus = null,
            mode = if (midLock) DirectorMode.IDLE else DirectorMode.HOLDING,
            notices = if (midLock) current.notices else persistentListOf(),
            lockText = state.text,
            ending = state.ending,
            scene = null,
            nudge = null,
        )
    if (lock.endsEpisode) cueBus.publish(endingCue(lastContext ?: OpContext.InScene), paused = false)
}
