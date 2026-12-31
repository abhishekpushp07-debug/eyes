package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.vm.Emit
import studio.script.model.ir.OpContext

/** A mid-episode lock pauses the queue before its completion marker. */
internal fun DirectorSnapshot.displayedLockIndex(emits: List<Emit>): Int? =
    when {
        ending != null -> {
            emits.indices.lastOrNull { (emits[it] as? Emit.Locked)?.endsEpisode == true }
        }

        lockText != null -> {
            (completedEmits until emits.size).firstOrNull { (emits[it] as? Emit.Locked)?.endsEpisode == false }
        }

        else -> {
            null
        }
    }

/** A restored lock has already played its cue. Only its remaining display time is due. */
internal fun Playback.enqueueLock(
    lock: Emit.Locked,
    alreadyDisplayed: Boolean,
) {
    if (!alreadyDisplayed) {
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

internal fun Playback.fixedWait(
    durationMs: Long,
    pace: Pace = rhythm,
) {
    progress.hold = pacing.scale(durationMs, pace)
    waitMs = (progress.hold - progress.offset).coerceAtLeast(ZERO_MS)
    progress.offset = ZERO_MS
    fixed = waitMs > ZERO_MS
}

/** [paidMs] of it are over. A restore does not wait for them again. */
internal fun Playback.endFixed(paidMs: Long) {
    fixed = false
    calls.ringsOut = false
    progress.hold = ZERO_MS
    paidHoldMs = paidMs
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
            readUntilMs = ZERO_MS,
        )
    if (lock.endsEpisode) cueBus.publish(endingCue(lastContext ?: OpContext.InScene), paused = false)
}
