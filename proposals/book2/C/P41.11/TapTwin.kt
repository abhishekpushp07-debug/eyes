package studio.surfaces.touch

import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockSurface
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.cross.OrderRow

internal object TapTwin {
    // Walk the revealed rows in display order. Only ClockSurface interprets and orders their times.
    class Interval<R : Any>(model: ClockModel<R>) {
        enum class Step(val start: Boolean, val delta: Int) {
            StartBack(true, -1), StartNext(true, 1), EndBack(false, -1), EndNext(false, 1)
        }

        private val clock = ClockSurface(model)
        private val rows = model.statements
        private var first = 0
        private var last = 0
        private var closed = false
        val start get() = rows.getOrNull(first)
        val end get() = rows.getOrNull(last)
        val canSubmit get() = !closed && rows.isNotEmpty()

        fun enabled(button: Step): Boolean =
            !closed && (if (button.start) first else last) + button.delta in rows.indices

        fun step(button: Step): Boolean {
            if (!enabled(button)) return false
            if (button.start) first += button.delta else last += button.delta
            return true
        }

        fun submit(send: (LongRange) -> Unit): Boolean {
            if (!canSubmit || !clock.begin(rows[first])) return false
            close()
            return clock.finish(rows[last], send)
        }

        fun close() { closed = true }
    }

    // The ledger supplies its immutable values reference while editable and null once signed.
    class Page(
        private val chips: List<String>,
        private val editable: () -> List<String?>?,
        private val write: (String, Int) -> Unit
    ) {
        class Pick internal constructor(val index: Int, internal val values: List<String?>)
        private var active: Pick? = null
        private var closed = false

        fun chip(index: Int, displayed: List<String?>): Pick? {
            if (closed || index !in chips.indices || displayed !== editable()) return null
            return Pick(index, displayed).also { active = it }
        }

        fun blank(pick: Pick, index: Int): Boolean {
            if (active !== pick) return false
            active = null
            if (index !in pick.values.indices || pick.values !== editable()) return false
            write(chips[pick.index], index)
            return true
        }

        fun cancel(pick: Pick) {
            if (active === pick) active = null
        }

        fun close() {
            closed = true
            active = null
        }
    }

    // Same fraction and step as CompareSurface's left/right keys. Supply wipe.fraction and wipe::set at click time.
    enum class Divider(private val step: Float) {
        Left(-0.05f), Right(0.05f);

        fun tap(fraction: Float, set: (Float) -> Boolean): Boolean =
            fraction in 0f..1f && set((fraction + step).coerceIn(0f, 1f))
    }

    // Arrows move the picture in fitted-frame units. Zoom preserves the point under the frame centre.
    enum class Picture(private val dx: Int = 0, private val dy: Int = 0, private val zoom: Double = 1.0) {
        Left(dx = -1), Right(dx = 1), Up(dy = -1), Down(dy = 1), In(zoom = 2.0), Out(zoom = 0.5);

        fun tap(view: SharedTransform, maxScale: Float, step: Float): SharedTransform {
            if (!maxScale.isFinite() || view.scale !in 1f..maxScale || step !in 0f..1f || step == 0f) return view
            val scale = minOf(maxScale.toDouble(), maxOf(1.0, view.scale * zoom)).toFloat()
            val bound = (scale - 1f) / 2f
            fun move(offset: Float, direction: Int): Float {
                val next = offset * (scale.toDouble() / view.scale) + direction * step
                return next.toFloat().coerceIn(-bound, bound).let { if (it == 0f) 0f else it }
            }
            return SharedTransform(scale, ImagePoint(move(view.pan.x, dx), move(view.pan.y, dy)))
        }
    }

    // Bind once per live row. Capture its revision when showing each item, never when handling a delayed tap.
    class Order<T : Any>(private val row: OrderRow<T>) {
        class Pick internal constructor(val index: Int, internal val revision: Long)

        private var active: Pick? = null
        private var closed = false

        fun item(index: Int, revision: Long): Pick? {
            if (closed || revision != row.revision || !row.canEdit(index) || row.at(index) == null) return null
            return Pick(index, revision).also { active = it }
        }

        fun slot(pick: Pick, destination: Int): Boolean =
            consume(pick) && row.move(pick.index, destination)

        fun remove(pick: Pick): Boolean = consume(pick) && row.remove(pick.index)

        fun cancel(pick: Pick) {
            if (active === pick) active = null
        }

        fun close() {
            closed = true
            active = null
        }

        private fun consume(pick: Pick): Boolean {
            if (active !== pick) return false
            active = null
            return pick.revision == row.revision
        }
    }
}
