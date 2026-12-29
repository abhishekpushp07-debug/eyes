package studio.render.scene3d.filament

/** Renderer-thread prefetch only. The visible state and its pickable still remain with the viewer. */
internal class StatePreload<Id : Any>(
    private val facade: Facade<Id>,
    secondaryAssets: List<Id>,
    secondObject: Id? = null,
) : AutoCloseable {
    enum class Step { LOADING, READY, FAILED }
    enum class Route { STAGED, BEHIND_WIPE, STILLS }

    interface Facade<Id> {
        /** Measured GPU texture bytes for the entire viewer, including partial uploads. */
        fun viewerBytes(): Long?

        /** Upper bound on additional bytes through completion, including transient overlap. */
        fun peakGrowth(id: Id): Long?

        /** Start or advance one hidden load. Enforce the absolute ceiling before every allocation. */
        fun pump(id: Id, viewerCeiling: Long): Step

        /** Cancel and destroy all prefetch work, including partially started and staged assets. */
        fun releasePreloads(): Boolean
    }

    private enum class Mode { WAITING, ACTIVE, DEMAND, CLOSED }

    private val queue = (listOfNotNull(secondObject) + secondaryAssets).distinct()
    private val staged = BooleanArray(queue.size)
    private var mode = Mode.WAITING
    private var cursor = 0
    private var ceiling = -1L
    private var busy = false

    fun firstFrameDrawn() {
        if (mode == Mode.WAITING) mode = Mode.ACTIVE
    }

    /** Call once per frame outside draw. Restart on rest if touch suspended the frame requests. */
    fun frame(atRest: Boolean): Boolean {
        if (!atRest || busy || mode != Mode.ACTIVE || cursor == queue.size) return false
        busy = true
        try {
            advance(queue[cursor])
        } catch (_: Exception) {
            close()
        } catch (_: LinkageError) {
            close()
        } finally {
            busy = false
            if (mode == Mode.CLOSED) release()
        }
        return mode == Mode.ACTIVE && cursor < queue.size
    }

    private fun advance(id: Id) {
        val used = facade.viewerBytes() ?: return close()
        if (used !in 0..TextureChoice.CAP_BYTES || mode == Mode.CLOSED) return close()
        if (ceiling < 0) {
            val peak = facade.peakGrowth(id)
            if (mode == Mode.CLOSED) return
            if (peak == null || peak !in 0..(TextureChoice.CAP_BYTES - used)) {
                cursor++
                return
            }
            ceiling = used + peak
        }
        if (used > ceiling) return close()
        val step = facade.pump(id, ceiling)
        if (mode == Mode.CLOSED || step == Step.FAILED) return close()
        val measured = facade.viewerBytes() ?: return close()
        if (measured !in 0..ceiling || mode == Mode.CLOSED) return close()
        if (step == Step.READY) {
            staged[cursor++] = true
            ceiling = -1L
        }
    }

    /** A miss hands the single loader to foreground work only after successful teardown. */
    fun request(id: Id): Route {
        if (busy || mode == Mode.WAITING || mode == Mode.CLOSED) return Route.STILLS
        val index = queue.indexOf(id)
        if (index < 0) return Route.STILLS
        if (mode == Mode.ACTIVE) {
            if (staged[index]) return Route.STAGED
            mode = Mode.DEMAND
            release()
        }
        return if (mode == Mode.DEMAND) Route.BEHIND_WIPE else Route.STILLS
    }

    override fun close() {
        val ownsPreloads = mode == Mode.ACTIVE || mode == Mode.WAITING
        mode = Mode.CLOSED
        if (ownsPreloads && !busy) release()
    }

    private fun release() {
        busy = true
        try {
            if (!facade.releasePreloads()) mode = Mode.CLOSED
        } catch (_: Exception) {
            mode = Mode.CLOSED
        } catch (_: LinkageError) {
            mode = Mode.CLOSED
        } finally {
            busy = false
        }
    }
}
