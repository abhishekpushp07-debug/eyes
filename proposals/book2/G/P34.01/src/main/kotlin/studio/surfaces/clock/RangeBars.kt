package studio.surfaces.clock

import studio.surfaces.clock.ClockLanes.Axis
import studio.surfaces.clock.ClockLanes.Hit

/** Build once per axis change. Only the vertical track changes when targets would overlap. */
internal class RangeBars(model: ClockModel<*>, axis: Axis, private val spacing: Double) {
    class Glyph(val at: Hit, val from: Double, val to: Double, val y: Double) {
        val dot get() = from == to
    }

    init { require(spacing.isFinite() && spacing > 0) }

    val glyphs = buildList {
        var top = 0
        for ((lane, source) in model.lanes.withIndex()) {
            val marks = source.statements
            val ends = mutableListOf<Double>()
            for (index in marks.indices.sortedBy { marks[it].minutes.from }) {
                val mark = marks[index]
                val from = axis.x(mark.minutes.from)
                val to = axis.x(mark.minutes.to)
                require(from.isFinite() && to.isFinite() && (mark.dot || to > from))
                var track = 0
                while (track < ends.size && from - ends[track] < spacing) track++
                if (track == ends.size) ends.add(to) else ends[track] = to
                val y = (top + track + 0.5) * spacing
                add(Glyph(Hit(lane, index), from, to, y))
            }
            top += ends.size
        }
    }

    val height = glyphs.maxOf { it.y } + spacing / 2

    /** Half-open touch boxes. Each dot owns the full minimum target and bars include both endpoints. */
    fun hit(x: Double, y: Double): Hit? {
        val half = spacing / 2
        for (glyph in glyphs) {
            if (y >= glyph.y - half && y < glyph.y + half &&
                x >= glyph.from - half && x < glyph.to + half) return glyph.at
        }
        return null
    }
}
