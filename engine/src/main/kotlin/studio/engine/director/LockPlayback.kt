package studio.engine.director

import kotlinx.collections.immutable.persistentListOf
import studio.engine.vm.Emit
import studio.engine.world.Item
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
    before: List<Emit>,
    alreadyDisplayed: Boolean,
) {
    if (!alreadyDisplayed) {
        queue.add {
            current = current.copy(mode = DirectorMode.HOLDING)
            if (lock.endsEpisode) lastWordsMs = lastWords(before)
            fixedWait(profile.endHoldMs)
        }
        queue.add { readScene() }
        queue.add { readLastWords() }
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

/**
 * After the evening nobody can scroll back, so what was said last stays until it can have been read: from the last message
 * of somebody else on, with all that stands under it. After a restore it has its whole time again.
 */
private fun Playback.lastWords(before: List<Emit>): Long {
    // A story fact is never seen: it takes no time, and it hides no message.
    val rows = before.filterIsInstance<Emit.ItemAdded>().filterNot { it.item.silent }
    val place = rows.lastOrNull()?.context
    if (place == null || place == OpContext.InScene) return ZERO_MS
    val there = rows.takeLastWhile { it.context == place }.map { it.item }
    val said = there.indexOfLast { it is Item.Bubble && it.from != player }
    return maxOf(profile.endHoldMs, there.drop(said.coerceAtLeast(FIRST)).sumOf(::reading) * SLOW / QUICK)
}

private fun Playback.readLastWords() {
    val left = maxOf(pacing.scale(lastWordsMs - profile.endHoldMs, rhythm), readOnMs)
    readOnMs = ZERO_MS
    if (left <= ZERO_MS) return
    paidHoldMs = profile.endHoldMs
    fixed = false
    waitMs = left
}

/** He is not through with the last words: from now on they have their whole time once more. */
internal fun Playback.readOn(slowly: Boolean) {
    if (lastWordsMs == ZERO_MS) return
    interrupt()
    val whole = pacing.scale(lastWordsMs, rhythm) * if (slowly) TWICE else ONCE
    if (fixed) readOnMs = whole - waitMs else waitMs = maxOf(waitMs, whole)
}

/** The engine counts with a quick reader. For the last words he may take half as long again. */
private const val SLOW = 3
private const val QUICK = 2
private const val FIRST = 0
private const val ONCE = 1
private const val TWICE = 2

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
    progress.hold = ZERO_MS
    paidHoldMs = paidMs
}

private fun Playback.showLock(lock: Emit.Locked) {
    val state = lock.lockState()
    target = null
    midLock = !lock.endsEpisode
    progress.hold = ZERO_MS
    paidHoldMs = ZERO_MS
    lastWordsMs = ZERO_MS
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
