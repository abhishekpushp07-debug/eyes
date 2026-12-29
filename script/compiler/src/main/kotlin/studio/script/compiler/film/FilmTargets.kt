package studio.script.compiler.film

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.AssetId
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.TargetCall
import studio.script.compiler.bind.TimeHeads
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FrameClock
import kotlin.math.ceil
import kotlin.math.roundToLong

private const val SECOND = 1_000
private const val NOW = 0.0
private const val AFTER_ID = 1
private const val START = 0
private const val MOMENT = 1
private const val STRETCH = 2

/** How far beside a moment a finger may be when the writer says nothing. */
internal const val EASY = 0.5

/** The frame on the screen at this second. Null outside the film; its very end counts as its last frame. */
internal fun FrameClock.frame(second: Double): Int? =
    (second * SECOND).takeIf { it in NOW..durationMs.toDouble() }?.let { frameAt(it.roundToLong()) }

/**
 * Answers in a film of this episode, in seconds: `moment(yard, 12.4)`, `stretch(yard, 12, 15.5)`, `thing(yard, door)`.
 * A clip or a recording that has no `[[film]]` here is counted in frames, as [TimeHeads] reads it.
 */
internal object FilmTargets {
    /** A third number says how far beside it still counts. */
    fun moment(call: TargetCall): Target? {
        if (call.row("film") == null) return TimeHeads.moment(call)
        val (id, clock) = call.film() ?: return null
        val (at, within) = call.seconds(MOMENT) ?: return null
        return Moment(id, clock.answer(at.single()), clock.within(within))
    }

    fun stretch(call: TargetCall): Target? {
        if (call.row("film") == null) return TimeHeads.stretch(call)
        val (id, clock) = call.film() ?: return null
        val (ends, within) = call.seconds(STRETCH) ?: return null
        val (from, to) = ends.map { clock.answer(it) }
        return if (from <= to) Stretch(id, from, to, clock.within(within)) else null
    }

    /** The thing counts for as long as it is in the picture. */
    fun thing(call: TargetCall): Target? {
        if (call.row("film") == null) return TimeHeads.thing(call)
        val (id, clock) = call.film() ?: return null
        val name = call.parts.drop(AFTER_ID).singleOrNull() ?: return null
        val thing = call.row("film")?.children("things")?.firstOrNull { it["id"] == name }
        val seconds = thing?.children("path").orEmpty().map { it["at"]?.toDoubleOrNull() ?: return null }
        val frames = seconds.map { clock.answer(it) }.ifEmpty { listOf(START) }
        return RegionAt(id, frames.min(), name, frames.max())
    }

    /** A second the film does not have becomes the first frame it does not have, for [FairAnswer] to speak of. */
    private fun FrameClock.answer(second: Double): Int = frame(second) ?: frames

    private fun TargetCall.film(): Pair<AssetId, FrameClock>? {
        val size = row("film")?.data?.get("size") as? JsonObject ?: return null
        val (frames, fps) = listOf("frames", "fps").map { (size[it] as? JsonPrimitive)?.intOrNull ?: return null }
        return FrameClock.of(frames, fps)?.let { AssetId(parts.first()) to it }
    }

    /** As many seconds as wanted, and the tolerance. */
    private fun TargetCall.seconds(wanted: Int): Pair<List<Double>, Double>? {
        val numbers = parts.drop(AFTER_ID).map { it.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return null }
        if (numbers.size !in wanted..wanted.inc()) return null
        return numbers.take(wanted) to (numbers.getOrNull(wanted) ?: EASY).also { if (it < NOW) return null }
    }

    private fun FrameClock.within(seconds: Double): Int = ceil(seconds * fps).toInt()
}

/** The block of the binding file that the first word in the brackets names. */
internal fun TargetCall.row(kind: String): BindingBlock? =
    scope.file.blocks(kind).firstOrNull { it["id"] == parts.first() }
