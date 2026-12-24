package studio.render.scene3d.host

import kotlin.math.max
import kotlin.math.roundToInt

private const val FIRST_GENERATION = 0L
private const val MIN_SIDE = 1
private const val MAX_SIDE = 1440
private const val ORIGINAL_SCALE = 1.0
private const val ZERO_SCALE = 0.0

internal data class RenderSize(
    val width: Int,
    val height: Int,
) {
    init {
        require(width in MIN_SIDE..MAX_SIDE && height in MIN_SIDE..MAX_SIDE)
    }

    val aspect: Double get() = width.toDouble() / height
}

internal interface SurfaceDriver<S : Any, C : Any> {
    fun create(surface: S): C

    fun viewportAndProjection(
        chain: C,
        size: RenderSize,
    )

    fun flushAndWait()

    fun destroy(chain: C)
}

internal class SwapChainOwner<S : Any, C : Any>(
    private val driver: SurfaceDriver<S, C>,
) : AutoCloseable {
    private var generation = FIRST_GENERATION
    private var chain: C? = null
    private var size: RenderSize? = null
    private var submitted = false

    fun attach(
        surface: S,
        requested: RenderSize,
    ) {
        val ticket = ++generation
        detach()
        if (ticket != generation) return
        val created = driver.create(surface)
        if (ticket != generation) {
            destroy(created, false)
            return
        }
        chain = created
        var configured = false
        try {
            resize(requested)
            configured = true
        } finally {
            if (!configured && ticket == generation) close()
        }
    }

    fun resize(requested: RenderSize) {
        val current = chain ?: return
        if (requested == size) return
        val ticket = generation
        driver.viewportAndProjection(current, requested)
        if (ticket == generation) size = requested
    }

    fun frameSubmitted() {
        submitted = chain != null
    }

    override fun close() {
        // Invalidate an in-flight create even before it has returned a chain.
        generation++
        detach()
    }

    private fun detach() {
        val current = chain ?: return
        val needsFlush = submitted
        chain = null
        size = null
        submitted = false
        destroy(current, needsFlush)
    }

    private fun destroy(
        current: C,
        needsFlush: Boolean,
    ) {
        try {
            if (needsFlush) driver.flushAndWait()
        } finally {
            try {
                driver.destroy(current)
            } finally {
                driver.flushAndWait()
            }
        }
    }

    companion object {
        fun dimensions(
            width: Int,
            height: Int,
            scale: Double,
        ): RenderSize? {
            if (width < MIN_SIDE || height < MIN_SIDE || !scale.isFinite() || scale <= ZERO_SCALE) return null
            val ratio = minOf(ORIGINAL_SCALE, scale, MAX_SIDE.toDouble() / max(width, height))
            return RenderSize(
                (width * ratio).roundToInt().coerceAtLeast(MIN_SIDE),
                (height * ratio).roundToInt().coerceAtLeast(MIN_SIDE),
            )
        }
    }
}
