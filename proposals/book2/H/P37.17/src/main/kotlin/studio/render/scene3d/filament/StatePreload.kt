package studio.render.scene3d.filament

/** One renderer-thread loader. The viewer owns the visible state and its pickable still. */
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

        /** Cancel all partial and staged loads. On success the same facade can start a fresh load. */
        fun releasePreloads(): Boolean
    }

    data class Textures(val specs: List<TextureSpec>, val overlapBytes: Long)
    data class Upload(val specs: List<TextureSpec>, val plan: TexturePlan, val peakBytes: Long)

    /** Plan once per asset. Every step borrows the same layout, formats and filtering settings. */
    class PlannedFacade<Id : Any>(
        private val caps: TextureCaps,
        private val reference: Boolean,
        private val measure: () -> Long?,
        private val describe: (Id) -> Textures?,
        private val upload: (Id, Upload, Long) -> Step,
        private val release: () -> Boolean,
    ) : Facade<Id> {
        private var pending: Pair<Id, Upload>? = null

        override fun viewerBytes() = measure()

        override fun peakGrowth(id: Id): Long? {
            pending = null
            val textures = describe(id) ?: return null
            val specs = textures.specs.toList()
            val plan = TextureChoice.plan(caps, reference, specs) ?: return null
            if (textures.overlapBytes !in 0..(TextureChoice.CAP_BYTES - plan.bytes)) return null
            val peak = plan.bytes + textures.overlapBytes
            pending = id to Upload(specs, plan, peak)
            return peak
        }

        override fun pump(id: Id, viewerCeiling: Long): Step {
            val (asset, batch) = pending ?: return Step.FAILED
            if (id != asset || viewerCeiling !in batch.peakBytes..TextureChoice.CAP_BYTES) return Step.FAILED
            val step = upload(id, batch, viewerCeiling)
            if (step != Step.LOADING) pending = null
            return step
        }

        override fun releasePreloads(): Boolean {
            pending = null
            return release()
        }
    }

    private enum class Mode { WAITING, ACTIVE, IDLE, AWAITING_WIPE, DEMAND, CLOSED }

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
        whileActive { advance(queue[cursor]) }
        return mode == Mode.ACTIVE && cursor < queue.size
    }

    private inline fun whileActive(action: () -> Unit) {
        busy = true
        try {
            action()
        } catch (_: Exception) {
            close()
        } catch (_: LinkageError) {
            close()
        } catch (_: OutOfMemoryError) {
            close()
        } finally {
            busy = false
            if (mode == Mode.CLOSED) release()
        }
    }

    private fun advance(id: Id) {
        val used = facade.viewerBytes() ?: return close()
        if (used !in 0..TextureChoice.CAP_BYTES || mode == Mode.CLOSED) return close()
        if (ceiling < 0) {
            val peak = facade.peakGrowth(id)
            if (mode == Mode.CLOSED) return
            if (peak == null || peak !in 0..(TextureChoice.CAP_BYTES - used)) {
                if (mode == Mode.DEMAND) return close()
                cursor++
                return
            }
            ceiling = used + peak
            val current = facade.viewerBytes() ?: return close()
            if (mode == Mode.CLOSED || current !in 0..used) return close()
        }
        if (used > ceiling) return close()
        val step = facade.pump(id, ceiling)
        if (mode == Mode.CLOSED || step == Step.FAILED) return close()
        val measured = facade.viewerBytes() ?: return close()
        if (measured !in 0..ceiling || mode == Mode.CLOSED) return close()
        if (step == Step.READY) {
            staged[cursor] = true
            if (mode == Mode.ACTIVE) cursor++
            ceiling = -1L
        }
    }

    /** A miss drops hidden assets before the wipe. The viewer must pin any visible asset separately. */
    fun request(id: Id): Route {
        if (busy || mode == Mode.WAITING || mode == Mode.CLOSED) return Route.STILLS
        val index = queue.indexOf(id)
        if (index < 0) return Route.STILLS
        if (staged[index]) {
            whileActive {
                val limit = if (ceiling < 0) TextureChoice.CAP_BYTES else ceiling
                if (facade.viewerBytes() !in 0..limit) close()
            }
            return if (mode == Mode.CLOSED) Route.STILLS else Route.STAGED
        }
        if (mode == Mode.DEMAND && index == cursor) return Route.BEHIND_WIPE
        val ownsLoads = mode == Mode.ACTIVE || mode == Mode.DEMAND
        mode = Mode.AWAITING_WIPE
        if (ownsLoads) release()
        if (mode == Mode.CLOSED) return Route.STILLS
        cursor = index
        return Route.BEHIND_WIPE
    }

    /** Return to the primary asset without discarding unrelated speculative loads. */
    fun cancelDemand() {
        if (mode != Mode.AWAITING_WIPE && mode != Mode.DEMAND) return
        if (busy) return close()
        val ownsLoads = mode == Mode.DEMAND
        mode = Mode.IDLE
        if (ownsLoads) release()
    }

    /** Advance only the requested asset, once per covered frame. Stale wipe callbacks cannot switch targets. */
    fun wipeFrame(id: Id, atRest: Boolean): Route {
        if (busy || (mode != Mode.AWAITING_WIPE && mode != Mode.DEMAND) || id != queue[cursor]) return Route.STILLS
        if (staged[cursor]) return request(id)
        if (!atRest) return Route.BEHIND_WIPE
        mode = Mode.DEMAND
        whileActive { advance(id) }
        return when {
            mode == Mode.CLOSED -> Route.STILLS
            staged[cursor] -> Route.STAGED
            else -> Route.BEHIND_WIPE
        }
    }

    override fun close() {
        val ownsPreloads = mode == Mode.WAITING || mode == Mode.ACTIVE || mode == Mode.DEMAND
        mode = Mode.CLOSED
        if (ownsPreloads && !busy) release()
    }

    private fun release() {
        staged.fill(false)
        ceiling = -1L
        busy = true
        try {
            if (!facade.releasePreloads()) mode = Mode.CLOSED
            if (mode != Mode.CLOSED && facade.viewerBytes() !in 0..TextureChoice.CAP_BYTES) mode = Mode.CLOSED
        } catch (_: Exception) {
            mode = Mode.CLOSED
        } catch (_: LinkageError) {
            mode = Mode.CLOSED
        } catch (_: OutOfMemoryError) {
            mode = Mode.CLOSED
        } finally {
            busy = false
        }
    }
}
