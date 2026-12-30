package studio.engine.director

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.world.Ctx
import kotlin.math.roundToLong

internal data class Interruption(
    val at: Long,
    val mode: DirectorMode,
    val focus: Ctx?,
    val clockWaiting: Boolean,
)

internal fun Playback.freeze() {
    if (paused != null || current.mode == DirectorMode.ENDED) return
    interrupt()
    refreshAutoSend()
    calls.speech.rest(true)
    paused = Interruption(clock.monotonicMs(), current.mode, current.focus, current.clockWaitUntilMs != null)
    if (typingMs > ZERO_MS) waitMs = typingMs
    current =
        current.copy(
            mode = DirectorMode.PAUSED,
            typing = persistentMapOf(),
            recap = current.recap?.takeIf { it.page },
            clockWaitUntilMs = null,
        )
    runClocks(live = false)
}

internal fun Playback.thaw() {
    val pause = paused ?: return
    paused = null
    calls.speech.rest(false)
    if (fixed && progress.hold > ZERO_MS && current.pace == Pace.INSTANT) {
        waitMs = ZERO_MS
        progress.hold = ZERO_MS
    }
    val away = clock.monotonicMs() - pause.at
    // A page that he has not left stays, however short he was away this time.
    val open = current.recap?.takeIf { it.awayMs >= away }
    val recap = open ?: Recap(current.notices, away).takeIf { away > profile.ceilMs }
    clocks.covered = recap?.page == true
    current =
        current.copy(
            mode = pause.mode,
            typing = dots.active,
            recap = recap,
            clockWaitUntilMs = if (pause.clockWaiting) clockWaitDeadline() else null,
        )
    if (pause.focus != current.focus) changeFocus(pause.focus)
    comeAnyway()
}

/** Another life has called him away. What was being said is said again, and no clock has less for him than he needs to look. */
internal fun Playback.giveBack() {
    // The app may be there again a moment before anybody knows why he was away.
    if (paused == null) interrupt()
    clocks.leave(BACK_MS)
    if (calls.speech.speaks) rewait?.let { waitMs = it() }
    thaw()
}

/** The page and the clocks behind it go together. */
internal fun Playback.leaveRecap() {
    interrupt()
    clocks.covered = false
    current = current.copy(recap = null)
}

internal fun Playback.changePace(pace: Pace) {
    if (current.pace == pace) return
    interrupt()
    clocks.span = clocks.span.takeUnless { pace == Pace.INSTANT }
    if (keepsOwnTime(pace)) {
        current = current.copy(pace = pace)
        return
    }
    val typing = typingMs > ZERO_MS || current.composing != null
    val before = multiplier(paceNow(), typing)
    val after = multiplier(paceNow(pace), typing)
    val factor = if (before == NONE) NONE else after / before
    waitMs = (waitMs * factor).roundToLong()
    if (fixed) progress.hold = (progress.hold * factor).roundToLong()
    if (progress.offset > ZERO_MS) progress.offset = (progress.offset * factor).roundToLong()
    if (readingScene && progress.hold > ZERO_MS) progress.hold = pacing.scale(profile.endHoldMs, paceNow(pace))
    refreshAutoSend()
    typingMs = (typingMs * factor).roundToLong()
    current =
        current.copy(
            pace = pace,
            silence = current.silence?.copy(remainingMs = waitMs),
            clockWaitUntilMs = current.clockWaitUntilMs?.let { clockWaitDeadline() },
        )
}

/** The evening does, and so does a phone that rings. Everything else follows the pace. */
private fun Playback.keepsOwnTime(pace: Pace): Boolean =
    clocks.keepsTime || (pace != Pace.INSTANT && (calls.waits || waitMs == UNTIL_TAP_MS))

// Keep the tap token stable across unrelated wakeups for receipts or presence.
private fun Playback.refreshAutoSend() {
    val line = current.ready ?: return
    if (line.autoSendRemainingMs != null && line.autoSendRemainingMs != waitMs) {
        current = current.copy(ready = line.copy(autoSendRemainingMs = waitMs))
    }
}

private fun Playback.hasBlockedHold(): Boolean =
    progress.offset > ZERO_MS || (paused != null && fixed && progress.hold > ZERO_MS)

private fun Playback.multiplier(
    pace: Pace,
    typing: Boolean,
): Double =
    when {
        readingScene -> sceneExitMs(pace).toDouble()

        pace == Pace.NORMAL -> FULL

        // Preserve normal milliseconds until the blocked hold actually resumes.
        pace == Pace.INSTANT && hasBlockedHold() -> FULL

        pace == Pace.INSTANT -> NONE

        typing -> profile.fastTypingMultiplier

        else -> profile.fastMultiplier
    }

internal fun Playback.skipOne() {
    if (fixed || waitMs == ZERO_MS || composer.active != null || clocks.keepsTime) return
    if (current.mode != DirectorMode.HOLDING && current.mode != DirectorMode.REVEALING) return
    cancelWait()
    skipping = true
}

private const val BACK_MS = 5_000L
private const val FULL = 1.0
private const val NONE = 0.0

internal fun Playback.tapIfCurrent(expected: DirectorState): Boolean {
    val composing = expected.composing != null && current.composing != null
    val ready = expected.ready != null && current.ready === expected.ready
    val matched = (composing || ready) && current.mode == expected.mode && current.focus == expected.focus
    if (matched) tapSend()
    return matched
}
