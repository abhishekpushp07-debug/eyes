package studio.engine.director

import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.Curve
import studio.kernel.Graphemes
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.ir.Body
import kotlin.math.roundToLong

/** Only authored minutes and character profiles affect timing. No draws from the story RNG. */
internal class PacingMath(
    val profile: PacingProfile,
    cast: Cast,
) {
    private val contacts = cast.contacts.associateBy { it.id }

    fun gapBefore(
        item: Item,
        previous: Item?,
        pace: Pace = Pace.NORMAL,
    ): Long {
        val at = item.storyTime
        val before = previous?.storyTime
        val gap =
            when {
                at != null && before != null && at > before -> {
                    compressed(at - before)
                }

                item is Item.Bubble && previous is Item.Bubble && item.from == previous.from -> {
                    val burst = contacts[item.from]?.typing?.burstGapMs ?: profile.bubbleGapMs
                    minOf(burst, profile.bubbleGapMs)
                }

                else -> {
                    profile.bubbleGapMs
                }
            }
        return scale(gap, pace)
    }

    /** The title's quickest typist writes about as fast as people read. */
    fun readingFor(text: String): Long = (Graphemes.count(text) * SECOND_MS / profile.maxCps).roundToLong()

    fun typingFor(
        bubble: Item.Bubble,
        pace: Pace = Pace.NORMAL,
    ): Long {
        if (bubble.meta.sendsItself) return NONE
        val sender = contacts[bubble.from] ?: return NONE
        if (!sender.typing.indicator || sender.kind == ContactKind.ME || sender.kind == ContactKind.SYSTEM) return NONE
        val body = bubble.body
        val duration =
            if (body is Body.Text) {
                val ms = Graphemes.count(body.text) * SECOND_MS / sender.typing.cps
                ms.roundToLong().coerceIn(profile.minTypingMs, profile.maxTypingMs)
            } else {
                profile.minTypingMs
            }
        return scale(duration, pace, typing = true)
    }

    fun compressed(minutes: Long): Long = Curve.compressGap(minutes, profile.floorMs, profile.ceilMs, profile.scale)

    fun scale(
        ms: Long,
        pace: Pace,
        typing: Boolean = false,
    ): Long =
        when (pace) {
            Pace.NORMAL -> ms
            Pace.FAST -> (ms * if (typing) profile.fastTypingMultiplier else profile.fastMultiplier).roundToLong()
            Pace.INSTANT -> NONE
        }

    private companion object {
        const val NONE = 0L
        const val SECOND_MS = 1_000.0
    }
}
