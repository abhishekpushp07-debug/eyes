package studio.render.scene3d.filament

internal enum class Resource { VIEWS, SCENES, ASSETS, RENDERER, SWAP_CHAIN, ENGINE }

internal interface EngineDriver<E : Any> {
    fun create(): E

    fun destroy(
        engine: E,
        resource: Resource,
    )
}

/**
 * The process owner injects its main thread and posts the idle callback on that thread.
 * A lease belongs to one engine generation. A late close after a title switch is harmless.
 */
internal class EngineHolder<E : Any>(
    private val main: Thread,
    private val driver: EngineDriver<E>,
    private val schedule: (delayMs: Long, release: () -> Unit) -> (() -> Unit),
) {
    private var engine: E? = null
    private var generation = FIRST_GENERATION
    private var criticalFor: Long? = null
    private var leases = NO_LEASES
    private var cancelIdle: (() -> Unit)? = null
    private var timerOwner: Lease? = null
    private var unavailable = false
    private var opening = false
    private var releasing = false

    var refusal: Refusal? = null
        private set

    inner class Lease internal constructor(
        val instance: E,
        private val issued: Long,
    ) : AutoCloseable {
        private var returned = false

        override fun close() {
            checkMain()
            if (returned || issued != generation) return
            returned = true
            if (--leases != NO_LEASES) return
            timerOwner = this
            val cancel =
                guarded {
                    schedule(IDLE_MS) {
                        checkMain()
                        if (timerOwner === this && issued == generation && leases == NO_LEASES) release()
                    }
                } ?: return
            if (timerOwner === this) cancelIdle = cancel else guarded { cancel() }
        }
    }

    fun open(
        probe: Probe,
        retirePrevious: () -> Unit = {},
    ): Lease? {
        checkMain()
        if (opening || releasing) return null
        refusal = if (unavailable) Refusal.ENGINE else probe.refusal()
        if (refusal != null) return null
        val expected = generation
        opening = true
        try {
            // A failed teardown invalidates the generation before any replacement can borrow it.
            guarded { retirePrevious() }
            disarm()
            if (generation != expected || unavailable) return null
            val instance = engine ?: guarded { driver.create() } ?: return null
            if (generation != expected) {
                destroy(instance)
                return null
            }
            engine = instance
            leases++
            return Lease(instance, generation)
        } finally {
            opening = false
        }
    }

    fun trim() {
        checkMain()
        if (leases == NO_LEASES) release()
    }

    /** A replacement can borrow this engine before the posted safe point. Retire its current viewer. */
    fun trimCritical(retireCurrent: () -> Unit) {
        checkMain()
        val expected = generation
        if (engine == null || criticalFor == expected) return
        criticalFor = expected
        guarded {
            schedule(NEXT_TURN) {
                checkMain()
                if (generation == expected) guarded(retireCurrent)
                if (generation == expected) release()
            }
        }
    }

    fun fail() {
        checkMain()
        unavailable = true
        refusal = Refusal.ENGINE
        release()
    }

    fun release() {
        checkMain()
        if (releasing) return
        generation++
        val current = engine ?: return
        engine = null
        leases = NO_LEASES
        releasing = true
        try {
            disarm()
        } finally {
            try {
                destroy(current)
            } finally {
                releasing = false
            }
        }
    }

    private fun disarm() {
        timerOwner = null
        val cancel = cancelIdle ?: return
        cancelIdle = null
        guarded { cancel() }
    }

    private fun destroy(current: E) {
        for (resource in Resource.entries) {
            guarded { driver.destroy(current, resource) }
        }
    }

    private inline fun <T> guarded(block: () -> T): T? =
        try {
            block()
        } catch (_: LinkageError) {
            fail()
            null
        } catch (_: Exception) {
            fail()
            null
        }

    private fun checkMain() {
        check(Thread.currentThread() === main)
    }

    private companion object {
        const val FIRST_GENERATION = 0L
        const val NEXT_TURN = 0L
        const val NO_LEASES = 0
        const val IDLE_MS = 60_000L
    }
}
