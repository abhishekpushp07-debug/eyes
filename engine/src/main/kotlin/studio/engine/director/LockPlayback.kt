package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.vm.Emit

/** Locks are queued after all earlier item reveals, even when the VM has already ended. */
internal fun Playback.enqueueLock(lock: Emit.Locked) {
    val state = lock.lockState()
    queue.add {
        current = current.copy(mode = DirectorMode.HOLDING)
        waitMs = pacing.scale(profile.endHoldMs, current.pace)
        fixed = waitMs > ZERO_MS
    }
    queue.add {
        target = null
        midLock = !lock.endsEpisode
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
        if (lock.endsEpisode) {
            cueBus.publish(endingCue(lastContext ?: studio.script.model.ir.OpContext.InScene), paused = false)
            waitMs = pacing.scale(profile.minimumLockMs, current.pace)
        }
        fixed = waitMs > ZERO_MS
    }
    if (lock.endsEpisode) {
        queue.add {
            fixed = false
            current = current.copy(mode = DirectorMode.ENDED)
        }
    }
}
