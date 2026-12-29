package studio.surfaces.touch

import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.cross.OrderRow

internal object TapTwin {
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
