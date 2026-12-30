package studio.script.compiler.film

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.AssetId
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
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
private const val MILLIS = 1_000.0
private const val NOW = 0.0
private const val AFTER_ID = 1
private const val AFTER_NAME = 2
private const val START = 0
private const val IS = '='
private const val AT = "at"
private const val FROM = "from"
private const val TO = "to"
private const val WITHIN = "within"

/** How far beside a moment a finger may be when the writer says nothing. */
internal const val EASY = 0.5

/** The frame on the screen at this second. Null outside the film; its very end counts as its last frame. */
internal fun FrameClock.frame(second: Double): Int? =
    (second * SECOND).takeIf { it in NOW..durationMs.toDouble() }?.let { frameAt(it.roundToLong()) }

/**
 * Answers in a film of this episode, in seconds: `moment(yard, 12.4)`, `stretch(yard, 12, 15.5)`, `thing(yard, door)`.
 * Each number may carry its name, `within = 0.5`, and the film may be written `clip(yard)`. What has no `[[film]]` here
 * is counted in frames, as [TimeHeads] reads it, and [RowlessFilms] refuses it if it is a film all the same.
 */
internal object FilmTargets {
    /** A third number says how far beside it still counts. */
    fun moment(call: TargetCall): Target? =
        call.film(TimeHeads::moment) { film ->
            val said = film.numbers(AFTER_ID, AT, WITHIN) ?: return@film null
            val at = said[AT] ?: return@film null
            film.within(said)?.let { Moment(film.id, film.frame(at), it) }
        }

    fun stretch(call: TargetCall): Target? =
        call.film(TimeHeads::stretch) { film ->
            val said = film.numbers(AFTER_ID, FROM, TO, WITHIN) ?: return@film null
            val (from, to) = listOf(FROM, TO).map { film.frame(said[it] ?: return@film null) }
            film.within(said)?.takeIf { from <= to }?.let { Stretch(film.id, from, to, it) }
        }

    /** The thing counts for as long as it is in the picture, or for the part of that time which the numbers name. */
    fun thing(call: TargetCall): Target? =
        call.film(TimeHeads::thing) { film ->
            val said = film.numbers(AFTER_NAME, FROM, TO) ?: return@film null
            val name = call.parts[AFTER_ID]
            val there = film.path(name) ?: return@film null
            val from = said[FROM]?.let(film::frame) ?: there.min()
            val to = said[TO]?.let(film::frame) ?: there.max()
            if (from <= to) RegionAt(film.id, from, name, to) else null
        }

    private fun TargetCall.film(
        frames: (TargetCall) -> Target?,
        seconds: (FilmCall) -> Target?,
    ): Target? {
        val id = parts.first().removeSurrounding("clip(", ")").trim()
        val row = scope.file.film(id) ?: return frames(this)
        return row.clock()?.let { seconds(FilmCall(AssetId(id), it, row, parts)) }
    }
}

private fun BindingFile.film(id: String): BindingBlock? = blocks("film").firstOrNull { it["id"] == id }

private fun BindingBlock.clock(): FrameClock? {
    val size = data["size"] as? JsonObject ?: return null
    val (all, fps) = listOf("frames", "fps").map { (size[it] as? JsonPrimitive)?.intOrNull ?: return null }
    return FrameClock.of(all, fps)
}

/** [frames] as an answer writes them once the film [clip] has its row here: in seconds. Null without a row. */
internal fun BindingFile.seconds(
    clip: AssetId,
    frames: List<Int>,
): List<String>? = film(clip.value)?.clock()?.let { clock -> frames.map { (clock.millisAt(it) / MILLIS).toString() } }

/** How many frames beside it count for an answer in the film [clip] that says nothing of it. Null without a row. */
internal fun BindingFile.easy(clip: AssetId): Int? = film(clip.value)?.clock()?.let { ceil(EASY * it.fps).toInt() }

/** An answer in a film of this file, with the row of that film. */
private class FilmCall(
    val id: AssetId,
    private val clock: FrameClock,
    private val row: BindingBlock,
    private val parts: List<String>,
) {
    /** A second the film does not have becomes the first frame it does not have, for [FairAnswer] to speak of. */
    fun frame(second: Double): Int = clock.frame(second) ?: clock.frames

    /** Null for less than nothing. Whole milliseconds first: 2.24 * 25 is a hair above 56, and that hair would be a frame. */
    fun within(said: Map<String, Double>): Int? =
        (said[WITHIN] ?: EASY).takeIf { it >= NOW }?.let {
            ceil((it * SECOND).roundToLong() * clock.fps / SECOND.toDouble()).toInt()
        }

    /** The frames in which the row places the thing. */
    fun path(thing: String): List<Int>? {
        val path =
            row
                .children("things")
                .firstOrNull { it["id"] == thing }
                ?.children("path")
                .orEmpty()
        return path.map { frame(it["at"]?.toDoubleOrNull() ?: return null) }.ifEmpty { listOf(START) }
    }

    /** The numbers from the part [after] on, in the order of [names] or each with its name. Null for anything else. */
    fun numbers(
        after: Int,
        vararg names: String,
    ): Map<String, Double>? {
        val said =
            parts.drop(after).mapIndexed { place, part ->
                val name = if (IS in part) part.substringBefore(IS).trim() else names.getOrNull(place)
                val number =
                    part
                        .substringAfter(IS)
                        .trim()
                        .toDoubleOrNull()
                        ?.takeIf(Double::isFinite)
                if (name !in names || number == null) return null
                name.orEmpty() to number
            }
        return said.toMap().takeIf { it.size == said.size && parts.size >= after }
    }
}

/** The block of the binding file that the first word in the brackets names. */
internal fun TargetCall.row(kind: String): BindingBlock? =
    scope.file.blocks(kind).firstOrNull { it["id"] == parts.first() }
