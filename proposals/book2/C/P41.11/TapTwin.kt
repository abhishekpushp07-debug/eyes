package studio.surfaces.touch

import studio.surfaces.cross.OrderRow

internal object TapTwin {
    // Same fraction and step as CompareSurface's left/right keys. Supply wipe.fraction and wipe::set at click time.
    enum class Divider(private val step: Float) {
        Left(-0.05f), Right(0.05f);

        fun tap(fraction: Float, set: (Float) -> Boolean): Boolean =
            fraction in 0f..1f && set((fraction + step).coerceIn(0f, 1f))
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
