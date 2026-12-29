package studio.apps.calls.sound

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import studio.engine.session.CallState
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.Sounds

private const val SECOND_MS = 600L
private const val QUIET_MS = 2_400L

/** What the phone allows at this moment. It is asked at each ring: he may turn the sound off while it rings. */
internal enum class Loudness { HEARD, FELT, SILENT }

/** What goes on for as long as it rings, here or at the other end. Only a ring in his own hand can be felt. */
internal enum class CallTone(
    private val sound: String,
    private val touch: HapticSpec?,
) {
    RING(Sounds.ring, Haptics.ring),
    RINGBACK(Sounds.ringback, null),
    ;

    fun once(
        loudness: Loudness,
        out: CallOutput,
    ) {
        if (loudness == Loudness.HEARD) out.sound(sound)
        if (loudness != Loudness.SILENT && touch != null) out.touch(touch)
    }
}

internal interface CallOutput {
    fun sound(id: String)

    fun touch(spec: HapticSpec)
}

/**
 * Twice, then quiet: three seconds, over and over, always from the beginning. [begins] is called at the start of each
 * round, on a silent phone too. The breath of the picture hangs on it, so sound and picture cannot drift apart.
 */
internal suspend fun CallTone?.play(
    loudness: () -> Loudness,
    out: CallOutput,
    begins: () -> Unit,
) {
    if (this == null) awaitCancellation()
    while (true) {
        begins()
        once(loudness(), out)
        delay(SECOND_MS)
        once(loudness(), out)
        delay(QUIET_MS)
    }
}

internal val CallState.tone: CallTone?
    get() =
        when (this) {
            is CallState.Ringing -> CallTone.RING
            is CallState.Dialing -> CallTone.RINGBACK
            CallState.Idle, is CallState.Connected, is CallState.Ended -> null
        }

/** The small click when the line opens and when it closes. A ring that nobody took ends in silence. */
internal fun clickBetween(
    before: CallState,
    now: CallState,
): String? =
    when {
        now is CallState.Connected && before.tone != null -> Sounds.unlock
        now !is CallState.Connected && before is CallState.Connected -> Sounds.lock
        else -> null
    }
