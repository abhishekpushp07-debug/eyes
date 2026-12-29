package studio.ui.phone.plan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import studio.script.model.scene.FloorPlan
import kotlin.math.abs

private const val A_SIXTH = 0.16f
private const val A_THIRD = 0.33f
private val shifts = listOf(NONE, -A_SIXTH, A_SIXTH, -A_THIRD, A_THIRD)
private const val EVEN = 0
private const val FARTHEST_STEP = 2
private const val WALL_COST = 3
private const val THING_COST = 1
private const val WHOLE = 1f

/** Lengths in pixels. [measure] gives the size of a written name. */
internal class PlanSizes(
    val disc: Float,
    val gap: Float,
    val band: Float,
    val reach: Float,
    val measure: (String) -> Size,
)

internal class PlacedPin(
    val pin: PlanPin,
    val centre: Offset,
)

internal class PlacedLabel(
    val text: String,
    val box: Rect,
)

/** Where every sign and every name goes in a picture of one size, and which names lie under a finger. */
internal class PlanSigns(
    private val plan: FloorPlan,
    pins: List<PlanPin>,
    private val sizes: PlanSizes,
    size: Size,
) {
    val layout = PlanLayout(plan.frame, size, sizes.band)
    private val outlines = plan.marks.map { mark -> mark.id to mark.outline.map(layout::toPicture) }
    private val doors =
        plan.walls.flatMap { wall ->
            wall.openings.map { it.id to listOf(layout.along(wall, it.start), layout.along(wall, it.start + it.width)) }
        }
    private val room = FreeRoom(Rect(Offset.Zero, size), sizes.gap)

    /** The band above the plan carries the north at its right end, the one below carries the ruler at its left end. */
    val north =
        Rect(layout.floor.right - sizes.band, layout.floor.top - sizes.band, layout.floor.right, layout.floor.top)
    val ruler = Rect(layout.floor.left, layout.floor.bottom, layout.floor.center.x, layout.floor.bottom + sizes.band)

    val pins: List<PlacedPin>
    val labels: List<PlacedLabel>

    init {
        room.take(north)
        room.take(ruler)
        plan.walls.forEach { wall ->
            room.avoid(
                listOf(wall.from, wall.to).map(layout::toPicture).box().inflate(sizes.gap * HALF),
                WALL_COST,
            )
        }
        // A stand and a cross are exact. A number may move aside, it belongs to a whole thing.
        val (loose, fixed) = pins.partition { it.sign is PlanSign.Thing }
        val placed = fixed.map { PlacedPin(it, layout.toPicture(it.at)) }
        placed.forEach {
            room.take(
                Rect(
                    it.centre,
                    if (it.pin.sign ==
                        PlanSign.Tape
                    ) {
                        sizes.gap
                    } else {
                        sizes.disc + sizes.gap
                    },
                ),
            )
        }
        outlines.filter { (_, corners) -> corners.size == POINT }.forEach { (_, corners) -> room.take(corners.place()) }
        this.pins = placed + loose.map(::number)
        outlines.forEach { (_, corners) -> room.avoid(corners.box(), THING_COST) }
        labels = names(loose)
    }

    private fun number(pin: PlanPin): PlacedPin {
        val point = layout.toPicture(pin.at)
        val disc = Size(sizes.disc * TWICE, sizes.disc * TWICE)
        val box =
            (EVEN..FARTHEST_STEP).firstNotNullOfOrNull { room.beside(Rect(point, (sizes.disc + sizes.gap) * it), disc) }
                ?: Rect(point, sizes.disc).also(room::take)
        return PlacedPin(pin, box.center)
    }

    /** What has a number is asked for, so its name comes first. Then rooms, then the rest. Large ones go before small ones. */
    private fun names(numbers: List<PlanPin>): List<PlacedLabel> {
        val (asked, rest) =
            plan.marks
                .zip(outlines) { mark, (_, corners) -> mark to corners.place() }
                .sortedByDescending { (_, box) -> box.width * box.height }
                .partition { (mark) -> numbers.any { it.id == mark.id } }
        val known = plan.marks.map { it.id }.toSet()
        val points = pins.filter { it.pin in numbers && it.pin.id !in known }
        return asked.mapNotNull { (mark, box) -> mark.label.asked(box) } +
            points.mapNotNull { it.pin.label.asked(Rect(it.centre, sizes.disc)) } +
            plan.areas.mapNotNull { area ->
                val box = area.corners.map(layout::toPicture).box()
                area.label.placed { room.within(box, it) ?: room.beside(box, it) }
            } +
            rest.mapNotNull { (mark, box) -> mark.label.beside(box) }
    }

    /** A name that is wider than what its thing stands on, as a lamp on a small table, still finds a place beside that. */
    private fun String.asked(thing: Rect): PlacedLabel? {
        val below =
            outlines
                .filter { (_, corners) ->
                    corners.holds(thing.center)
                }.map { (_, corners) -> corners.box() }
        return beside(thing) ?: below.maxByOrNull { it.width * it.height }?.let { beside(it) }
    }

    /** Nowhere rather than across a line. */
    private fun String.beside(thing: Rect): PlacedLabel? = placed { room.beside(thing, it, THING_COST) }

    private fun String.placed(place: (Size) -> Rect?): PlacedLabel? =
        takeIf(String::isNotBlank)?.let { place(sizes.measure(it)) }?.let { PlacedLabel(this, it) }

    /** A thing without an outline is drawn as large as a disc. */
    private fun List<Offset>.place(): Rect = singleOrNull()?.let { Rect(it, sizes.disc) } ?: box()

    /** Null for a thing that is only a point. */
    fun outline(id: String): List<Offset>? = outlines.find { it.first == id }?.second?.takeIf { it.size > POINT }

    /** Nearest first: the sign under the finger, then the smallest thing under it, then all that is within reach. */
    fun namesAt(finger: Offset): List<String> {
        val signs =
            pins.map { placed ->
                val away = (placed.centre - finger).getDistance()
                Near(placed.pin.id, if (away <= sizes.disc) Rank.SIGN else Rank.AROUND, away)
            }
        val things =
            outlines.map { (id, corners) ->
                if (corners.holds(
                        finger,
                    )
                ) {
                    Near(id, Rank.THING, corners.area())
                } else {
                    Near(id, Rank.AROUND, corners.away(finger))
                }
            }
        return (signs + things + doors.map { (id, ends) -> Near(id, Rank.AROUND, ends.away(finger)) })
            .filter { it.rank != Rank.AROUND || it.away <= sizes.reach }
            .sortedWith(compareBy(Near::rank, Near::away))
            .map(Near::id)
            .distinct()
    }
}

private enum class Rank { SIGN, THING, AROUND }

private class Near(
    val id: String,
    val rank: Rank,
    val away: Float,
)

/** The free part of the picture. Nothing covers what is taken. What is avoided has a price. */
private class FreeRoom(
    private val picture: Rect,
    private val gap: Float,
) {
    private val taken = mutableListOf<Rect>()
    private val avoided = mutableListOf<Pair<Rect, Int>>()

    fun take(box: Rect) {
        taken += box
    }

    fun avoid(
        box: Rect,
        price: Int,
    ) {
        avoided += box to price
    }

    /** On the thing itself if it is large enough, else beside it, but only for less than [dearest]. */
    fun beside(
        thing: Rect,
        size: Size,
        dearest: Int = Int.MAX_VALUE,
    ): Rect? {
        val own = size.around(thing.center)
        val alone = own.takeIf { (it.fits(thing) || thing.isEmpty) && it.free() && price(it) < dearest }
        return alone?.also(::keep) ?: cheapest(around(thing, size), dearest)
    }

    /** Somewhere in a room, the middle first. */
    fun within(
        area: Rect,
        size: Size,
    ): Rect? {
        val boxes =
            shifts.flatMap { y ->
                shifts.map { x ->
                    size.around(area.center + Offset(x * area.width, y * area.height))
                }
            }
        return cheapest(boxes.filter { it.fits(area) }, Int.MAX_VALUE)
    }

    private fun cheapest(
        boxes: List<Rect>,
        dearest: Int,
    ): Rect? {
        val prices = boxes.filter { it.free() }.associateWith(::price)
        return prices
            .minByOrNull { it.value }
            ?.takeIf { it.value < dearest }
            ?.key
            ?.also(::keep)
    }

    private fun keep(box: Rect) = take(box.inflate(gap * HALF))

    private fun Rect.free(): Boolean = fits(picture) && taken.none(::overlaps)

    private fun price(box: Rect): Int =
        avoided.sumOf { (other, cost) ->
            if (box.overlaps(other) &&
                !box.fits(other)
            ) {
                cost
            } else {
                EVEN
            }
        }

    /** Below, above, right, left, each in the middle, then moved along a little, at last past the middle of a thin thing. */
    private fun around(
        thing: Rect,
        size: Size,
    ): List<Rect> =
        (shifts + listOf(-HALF, HALF)).flatMap { shift ->
            val x = thing.center.x - size.width * HALF + shift * (maxOf(thing.width, size.width) + gap * TWICE)
            val y = thing.center.y - size.height * HALF + shift * (maxOf(thing.height, size.height) + gap * TWICE)
            listOf(
                Offset(x, thing.bottom + gap),
                Offset(x, thing.top - gap - size.height),
                Offset(thing.right + gap, y),
                Offset(thing.left - gap - size.width, y),
            ).map { Rect(it, size) }
        }

    private fun Size.around(centre: Offset): Rect = Rect(centre - Offset(width, height) * HALF, this)

    private fun Rect.fits(other: Rect): Boolean =
        left >= other.left && top >= other.top && right <= other.right && bottom <= other.bottom
}

private fun List<Offset>.box(): Rect = Rect(minOf { it.x }, minOf { it.y }, maxOf { it.x }, maxOf { it.y })

private fun List<Offset>.sides(): List<Pair<Offset, Offset>> = indices.map { this[it] to this[it.inc() % size] }

private fun List<Offset>.area(): Float =
    abs(sides().sumOf { (a, b) -> (a.x * b.y - b.x * a.y).toDouble() }).toFloat() * HALF

private fun List<Offset>.holds(point: Offset): Boolean =
    sides().count { (a, b) ->
        (a.y > point.y) != (b.y > point.y) && point.x < a.x + (b.x - a.x) * (point.y - a.y) / (b.y - a.y)
    } % TWICE != EVEN

private fun List<Offset>.away(point: Offset): Float =
    sides().minOf { (a, b) ->
        val along = b - a
        val length = along.getDistanceSquared()
        val share = if (length == NONE) NONE else ((point - a).dot(along) / length).coerceIn(NONE, WHOLE)
        (a + along * share - point).getDistance()
    }

private fun Offset.dot(other: Offset): Float = x * other.x + y * other.y
