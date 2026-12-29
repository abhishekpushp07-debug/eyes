package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target

private const val NAMED = 1
private const val MOMENT = 1
private const val STRETCH = 2
private const val EXACT = 0

/** Answers that point into time: a clip or a recording by its frames, or the clock of the story. */
internal object TimeHeads {
    /** `moment(clip, 310)`, and `moment(clip, 310, 4)` when four frames before and after it count too. */
    fun moment(call: TargetCall): Target? {
        val clip = call.clip() ?: return null
        val frames = call.frames(after = NAMED) ?: return null
        if (frames.size !in MOMENT..MOMENT.inc()) return null
        return Moment(clip, frames.first(), frames.getOrElse(MOMENT) { EXACT })
    }

    /** `stretch(clip, 310, 420)`, with a third number for how far each end may be off. */
    fun stretch(call: TargetCall): Target? {
        val clip = call.clip() ?: return null
        val frames = call.frames(after = NAMED) ?: return null
        if (frames.size !in STRETCH..STRETCH.inc() || frames[MOMENT] < frames.first()) return null
        return Stretch(clip, frames.first(), frames[MOMENT], frames.getOrElse(STRETCH) { EXACT })
    }

    /** `thing(clip, door, 310, 420)`: the door, tapped in any frame from the first number to the second. */
    fun thing(call: TargetCall): Target? {
        val clip = call.clip() ?: return null
        val region = call.parts.getOrNull(NAMED)?.word() ?: return null
        val frames = call.frames(after = NAMED.inc()) ?: return null
        if (frames.size !in MOMENT..STRETCH || frames.last() < frames.first()) return null
        return RegionAt(clip, frames.first(), region, frames.last())
    }

    fun span(call: TargetCall): Target? {
        if (call.parts.size !in STRETCH..STRETCH.inc()) return null
        val (from, to) = call.parts.map { instant(it.removeSurrounding("\""), call.ref).getOrNull() }
        if (from == null || to == null || to < from) return null
        val lane = call.parts.getOrNull(STRETCH)
        return if (lane == null || lane.word() != null) SpanTarget(from, to, lane) else null
    }

    private fun TargetCall.clip(): AssetId? = AssetId.of(parts.first()).getOrNull()

    private fun TargetCall.frames(after: Int): List<Int>? {
        val words = parts.drop(after)
        val frames = words.mapNotNull { word -> word.takeIf { it.all(Char::isDigit) }?.toIntOrNull() }
        return frames.takeIf { it.isNotEmpty() && it.size == words.size }
    }
}
