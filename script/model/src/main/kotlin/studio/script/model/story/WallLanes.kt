package studio.script.model.story

import studio.kernel.AssetId
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target

private const val MINUTE_MS = 60_000L
private const val ONE = 1
private const val NONE = 0L

/**
 * A part of a lane that is not quiet: a film, or without one a dark stretch. Places on the line, the end excluded. [cut]
 * milliseconds of the film lie before the line, because its lane has been slid.
 */
public data class LanePart(
    val from: Long,
    val until: Long,
    val film: AssetId? = null,
    val cut: Long = NONE,
) {
    public fun holds(place: Long): Boolean = place in from..<until
}

/** The lanes of a wall as they lie now. Everything the page draws, jumps to and marks comes from here. */
public class WallLanes(
    private val clock: WallClock,
) {
    private val lanes = clock.wall.feeds.associate { it.id to parts(it) }

    public operator fun get(feed: WallFeed): List<LanePart> = lanes[feed.id].orEmpty()

    /** Every stretch in which no camera has a picture. A camera whose record is over may have seen something: no hole. */
    public val holes: List<LanePart> =
        clock.wall.feeds
            .map { feed -> joined(this[feed].filter { it.film == null }) }
            .reduceOrNull { all, own -> all.flatMap { hole -> own.mapNotNull { hole.and(it) } } }
            .orEmpty()

    private val films = lanes.values.flatten().filter { it.film != null }

    /** Somebody moves somewhere. In between, the clock may hurry. */
    public fun busy(place: Long): Boolean = films.any { it.holds(place) }

    public fun next(place: Long): Long? = films.map { it.from }.filter { it > place }.minOrNull()

    public fun before(place: Long): Long? = films.map { it.from }.filter { it < place }.maxOrNull()

    private fun parts(feed: WallFeed): List<LanePart> {
        val moved = feed.camera.fastMs - clock.shift(feed)
        val films =
            feed.record.films.mapNotNull { piece ->
                val length =
                    clock.films[piece.film]
                        ?.size
                        ?.clock
                        ?.durationMs ?: return@mapNotNull null
                LanePart(piece.atMs + moved, piece.atMs + moved + length, piece.film)
            }
        val dark = feed.record.dark.map { LanePart(it.fromMs + moved, it.untilMs + moved) }
        val line = LanePart(clock.places.first, clock.places.last.inc())
        return (films + dark)
            .mapNotNull { part ->
                part.and(line)?.run { copy(cut = if (film == null) NONE else from - part.from) }
            }.sortedBy { it.from }
    }

    private fun joined(parts: List<LanePart>): List<LanePart> =
        parts.fold(emptyList()) { all, part ->
            val last = all.lastOrNull()
            if (last?.until == part.from) all.dropLast(ONE) + last.copy(until = part.until) else all + part
        }

    private fun LanePart.and(other: LanePart): LanePart? =
        copy(from = maxOf(from, other.from), until = minOf(until, other.until)).takeIf { it.from < it.until }
}

/** A hole as an answer: the same target as the same gap on a timeline, in the lane that carries the name of the wall. */
public fun WallSpec.gap(hole: LanePart): Target =
    hole.minutes().run { SpanTarget(span.starts + first, span.starts + last, id) }

/** The whole minutes a stretch touches, counted from the start of the wall: rounded outwards, as people name them. */
public fun LanePart.minutes(): LongRange = from.floorDiv(MINUTE_MS)..-(-until).floorDiv(MINUTE_MS)
