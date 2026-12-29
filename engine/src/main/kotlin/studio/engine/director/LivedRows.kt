package studio.engine.director

import studio.engine.vm.deadlineSeconds
import studio.script.model.ir.Op

/**
 * Whoever lives a story again has [Playback.lived], the operations he has met on his first road. These rows go by.
 * Everything new comes at his own pace, and so do the lines of an answer, which are no operations of their own.
 */
internal fun Playback.meet(pc: Int?) {
    known = pc != null && pc in lived
}

/** The pace he chose stays the one on the screen, so that nobody can read there what is new. */
internal fun Playback.paceNow(chosen: Pace = current.pace): Pace =
    if (known && chosen == Pace.NORMAL) Pace.FAST else chosen

/** Neither pace nor hurry moves anything in real time. */
internal val Playback.rhythm: Pace get() = if (clocks.keepsTime) Pace.NORMAL else paceNow()

/** The time of a question. One he has answered before waits as long as he likes. */
internal fun Playback.secondsFor(interaction: Int): Int? {
    val seconds = pack.deadlineSeconds(interaction) ?: return null
    val at = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == interaction }
    return seconds.takeUnless { at in lived }
}
