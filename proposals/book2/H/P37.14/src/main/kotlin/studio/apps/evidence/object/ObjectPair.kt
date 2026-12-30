package studio.apps.evidence.`object`

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import studio.render.scene3d.api.ViewPose

private const val MAX_ADDED = 110_000_000L - 1

/** Serialized session. The two stills remain available independently of the live viewer. */
internal class ObjectPair(
    upper: Item,
    lower: Item,
    private val tier: Tier,
    private val viewer: Viewer,
) : AutoCloseable {
    enum class Tier { Reference, Mid, Floor }
    enum class Side { Upper, Lower }

    /** Added bytes only. Count both stills and the one rig in shared, exclusive allocations by side. */
    data class Usage(val shared: Long, val upper: Long, val lower: Long, val reserved: Long = 0) {
        val free: Long get() = MAX_ADDED - shared - upper - lower - reserved

        /** Count each retained pool once. Reservations are capacity, not committed payload. */
        val retainedBytes: Long?
            get() {
                if (shared < 0 || upper !in 0L..(Long.MAX_VALUE - shared) ||
                    lower !in 0L..(Long.MAX_VALUE - shared - upper)) return null
                return shared + upper + lower
            }

        // Count retained growth only. Concurrent reservations already consume capacity.
        fun growthFrom(before: Usage): Long = maxOf(0L, shared - before.shared) +
            maxOf(0L, upper - before.upper) + maxOf(0L, lower - before.lower)
    }

    /** Upper bounds for new retained bytes plus simultaneous temporary bytes during one open. */
    data class Growth(val retained: Long, val staging: Long) {
        fun fits(bytes: Long) = retained in 1L..bytes && staging in 0L..(bytes - retained)
    }

    /** One rig. Close must release even partially opened views and must not throw. */
    interface Viewer : AutoCloseable {
        /** Terminal loss can occur before the session closes. Accounting reads may still succeed. */
        val retired: Boolean get() = false
        fun measure(): Usage?
        /** Allocation-free quote against the current slots, including any new shared allocations. */
        fun peakGrowth(side: Side, asset: String): Growth?
        fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean
        /** Serialize a fresh capacity check and peer release with any concurrent scratch reservations. */
        fun <T> withStableReservations(action: () -> T): T = action()
        fun release(side: Side)
    }

    /** Synchronous JVM renderer storage. The loader borrows fixed buffers and must not retain either. */
    class BufferViewer(
        private val sharedBytes: () -> Long?,
        private val layout: (Side, String) -> Growth?,
        private val allowAllocation: (bytes: Long, reserved: Long) -> Boolean,
        private val load: (Side, String, ByteArray, ByteArray) -> Boolean,
    ) : Viewer {
        constructor(
            sharedBytes: () -> Long?,
            layout: (Side, String) -> Growth?,
            load: (Side, String, ByteArray, ByteArray) -> Boolean,
        ) : this(sharedBytes, layout, { _, _ -> true }, load)

        private data class Quote(val side: Side, val asset: String, val growth: Growth)
        private val slots = arrayOfNulls<ByteArray>(2)
        private var pending: Quote? = null
        @Volatile private var closed = false
        override val retired: Boolean get() = closed
        private var reserved = 0L

        @Synchronized override fun measure(): Usage? {
            val shared = sharedBytes()?.takeIf { it in 0L..(MAX_ADDED - reserved) } ?: return null
            return Usage(shared, slots[0]?.size?.toLong() ?: 0L, slots[1]?.size?.toLong() ?: 0L, reserved)
        }

        // A terminal close inside the shared meter invalidates even a successful reading.
        private fun available(): Long? = if (closed) null else measure()?.free?.takeUnless { closed }

        @Synchronized private fun reserve(bytes: Long): Boolean {
            if (bytes !in 1L..(available() ?: return false)) return false
            reserved += bytes
            return true
        }

        // Keep the whole peak charged until the last reading confirms the loader can publish.
        @Synchronized private fun canContinue() = (available() ?: -1L) >= 0

        /** Concurrent scratch space. The action must release its bytes before returning or throwing. */
        fun withSharedBytes(bytes: Long, action: () -> Unit): Boolean {
            if (!reserve(bytes)) return false
            try {
                action()
            } finally {
                synchronized(this) { reserved -= bytes }
            }
            return true
        }

        override fun peakGrowth(side: Side, asset: String): Growth? {
            pending = null
            if (closed || slots[side.ordinal] != null) return null
            val growth = layout(side, asset) ?: return null
            if (closed || !growth.fits(MAX_ADDED)) return null
            pending = Quote(side, asset, growth)
            return growth
        }

        override fun open(side: Side, asset: String, maxGrowthBytes: Long): Boolean {
            val quote = pending ?: return false
            pending = null
            if (quote.side != side || quote.asset != asset) return false
            val growth = quote.growth
            val peak = growth.retained + growth.staging
            if (!growth.fits(maxGrowthBytes) || !reserve(peak)) return false
            var ready: ByteArray? = null
            try {
                val retained = allocate(growth.retained) ?: return false
                if (!canContinue()) return false
                val staging = allocate(growth.staging) ?: return false
                if (closed || !load(side, asset, retained, staging) || !canContinue()) return false
                ready = retained
            } finally {
                // A close during the load wins before any successful result can become visible.
                synchronized(this) {
                    reserved -= peak
                    if (closed) ready = null
                    slots[side.ordinal] = ready
                }
            }
            return ready != null
        }

        private fun allocate(bytes: Long): ByteArray? = try {
            // A host under pressure can veto either array after the full peak is reserved.
            if (allowAllocation(bytes, synchronized(this) { reserved }) && !closed) {
                ByteArray(bytes.toInt())
            } else null
        } catch (_: OutOfMemoryError) {
            null
        }

        /** Borrow only during the synchronous draw. */
        fun pixels(side: Side): ByteArray? = slots[side.ordinal]

        @Synchronized override fun <T> withStableReservations(action: () -> T): T = action()

        @Synchronized override fun release(side: Side) {
            pending = null
            slots[side.ordinal] = null
        }

        @Synchronized override fun close() {
            closed = true
            pending = null
            slots.fill(null)
        }
    }

    data class Still(val id: String, val pose: ViewPose)
    data class Item(
        val asset: String,
        val metres: Double,
        val pose: ViewPose,
        val stills: List<Still>,
        val liveBytes: Long?, // null for a still-only binding or a missing estimate
    )

    data class Frame(
        val asset: String,
        val pose: ViewPose,
        val spanPx: Double,
        val live: Boolean,
        val still: String?,
    )

    private val items = listOf(upper, lower).map { item ->
        item.copy(stills = item.stills.filter {
            it.id.isNotBlank() && it.pose.state == item.pose.state && it.pose.usable()
        })
    }
    private val valid = items.map { it.asset.isNotBlank() && it.metres.isFinite() && it.metres > 0 && it.pose.usable() }
    private val poses = arrayOf(upper.pose, if (!valid[0]) lower.pose else lower.pose.copy(
        lightAzimuth = upper.pose.lightAzimuth,
        lightElevation = upper.pose.lightElevation,
    ))
    private val longest = items.indices.maxOf { if (valid[it]) items[it].metres else 0.0 }
    private val displayed = arrayOfNulls<Frame>(2)
    private var displayedSpan = 0.0
    private var active = Side.Upper
    private val live = BooleanArray(2)
    private var stillsOnly = false
    private var closed = false

    var linked = true

    fun touch(side: Side) {
        active = side
    }

    fun orbit(side: Side, yaw: Float, pitch: Float) {
        if (!valid[side.ordinal] || (linked && false in valid) || !yaw.isFinite() || !pitch.isFinite()) return
        touch(side)
        val a = poses[side.ordinal]
        val b = if (linked) poses[1 - side.ordinal] else a
        val delta = pitch.coerceIn(-90f - minOf(a.pitch, b.pitch), 90f - maxOf(a.pitch, b.pitch))
        for (i in poses.indices) {
            if (linked || side.ordinal == i) {
                val pose = poses[i]
                poses[i] = pose.copy(yaw = (pose.yaw % 360f + yaw % 360f) % 360f, pitch = pose.pitch + delta)
            }
        }
    }

    fun light(azimuth: Float, elevation: Float) {
        if (!azimuth.isFinite() || elevation !in -90f..90f) return
        for (i in poses.indices) poses[i] = poses[i].copy(lightAzimuth = azimuth, lightElevation = elevation)
    }

    /** Drop the rig once on loss, trim or failed admission. Keep poses and the open question. */
    fun useStills() {
        if (stillsOnly) return
        stillsOnly = true
        live.fill(false)
        displayed.fill(null)
        viewer.close()
    }

    override fun close() {
        closed = true
        useStills()
    }

    private fun viewerLost(): Boolean {
        if (stillsOnly) return true
        // Reading host status can itself dispatch a trim or a close.
        return try {
            viewer.retired || stillsOnly
        } catch (_: OutOfMemoryError) {
            true
        } catch (_: Exception) {
            true
        }
    }

    private fun measured(): Usage? {
        // A successful host call can retire the rig while leaving the question open.
        if (viewerLost()) return null
        val bytes = viewer.measure() ?: return null
        if (viewerLost()) return null
        val retained = bytes.retainedBytes ?: return null
        if (bytes.reserved !in 0L..(MAX_ADDED - retained)) return null
        if ((bytes.upper > 0) != live[0] || (bytes.lower > 0) != live[1]) return null
        return bytes
    }

    private fun syncLive() {
        if (stillsOnly || tier == Tier.Floor) return
        try {
            var usage = measured() ?: return useStills()
            for (i in intArrayOf(active.ordinal, 1 - active.ordinal)) {
                if (!valid[i]) continue
                if (!live[i]) {
                    val side = Side.entries[i]
                    val item = items[i]
                    val estimate = item.liveBytes ?: continue
                    if (estimate !in 1L..(MAX_ADDED - usage.shared - usage.reserved)) continue
                    val quote = viewer.peakGrowth(side, item.asset)
                    if (viewerLost()) return useStills()
                    var bound = quote ?: continue
                    // Scratch work may have claimed capacity while the host priced the replacement.
                    usage = measured() ?: return useStills()
                    val capacity = MAX_ADDED - usage.shared - usage.reserved
                    if (estimate > capacity || !bound.fits(capacity)) continue
                    val other = 1 - i
                    if (side == active && live[other] && (tier == Tier.Mid || !bound.fits(usage.free))) {
                        // A worker may have claimed or returned capacity since the last measurement.
                        val canOpen = viewer.withStableReservations {
                            usage = measured() ?: return@withStableReservations null
                            val room = MAX_ADDED - usage.shared - usage.reserved
                            if (estimate > room || !bound.fits(room)) return@withStableReservations false
                            if (tier == Tier.Mid || !bound.fits(usage.free)) {
                                viewer.release(Side.entries[other])
                                live[other] = false
                            }
                            true
                        } ?: return useStills()
                        if (viewerLost()) return useStills()
                        if (!canOpen) continue
                        if (!live[other]) {
                            if (measured() == null) return useStills()
                            // A release invalidates the quote. Keep the old quote when both slots fit.
                            bound = viewer.peakGrowth(side, item.asset) ?: return useStills()
                            usage = measured() ?: return useStills()
                            if (!bound.fits(usage.free)) return useStills()
                        }
                    }
                    if (!bound.fits(usage.free)) continue
                    val before = usage
                    if (!viewer.open(side, item.asset, bound.retained + bound.staging)) return useStills()
                    if (stillsOnly) return
                    live[i] = true
                    usage = measured() ?: return useStills()
                    if (usage.growthFrom(before) > bound.retained) return useStills()
                }
                if (tier == Tier.Mid) return
            }
        } catch (_: OutOfMemoryError) {
            useStills()
        } catch (_: Exception) {
            useStills()
        }
    }

    /** Upper first. A non-live frame with no matching still is unavailable, never an unrelated state. */
    fun frames(spanPx: Double): List<Frame> {
        if (closed) return emptyList()
        if (spanPx.isFinite() && spanPx > 0) syncLive()
        // A terminal close inside the meter also cancels a refresh started by pick.
        if (closed) return emptyList()
        displayedSpan = spanPx
        return items.mapIndexed { i, item ->
            val pose = poses[i]
            val still = if (live[i] || !valid[i]) null else item.stills.minWithOrNull(
                compareBy<Still> { angleCost(pose.yaw, pose.pitch, it.pose.yaw, it.pose.pitch) }
                    .thenBy { abs(pose.distance.toDouble() - it.pose.distance) }
                    .thenBy {
                        angleCost(pose.lightAzimuth, pose.lightElevation, it.pose.lightAzimuth, it.pose.lightElevation)
                    }.thenBy { it.id },
            )?.id
            val span = if (valid[i] && longest.isFinite() && spanPx.isFinite() && spanPx > 0) {
                spanPx * (item.metres / longest)
            } else 0.0
            Frame(item.asset, pose, span, live[i], still).also { displayed[i] = it }
        }
    }

    /** Pick the displayed frame before a Mid touch changes its renderer. */
    fun pick(side: Side, spanPx: Double, hit: (Frame) -> String?, submit: (String, String) -> Unit) {
        if (closed || !spanPx.isFinite() || spanPx <= 0) return
        if (displayed[0] == null) frames(spanPx)
        if (displayedSpan != spanPx) return
        val frame = displayed[side.ordinal] ?: return
        if (frame.spanPx <= 0 || (!frame.live && frame.still == null)) return
        // A retired live frame cannot be hit or silently retargeted to a different still.
        if (frame.live && viewerLost()) return useStills()
        val hotspot = hit(frame)
        if (closed) return
        if (frame.live && viewerLost()) return useStills()
        touch(side)
        if (!hotspot.isNullOrBlank()) submit(frame.asset, hotspot)
    }
}

private fun ViewPose.usable() = yaw.isFinite() && pitch in -90f..90f && distance.isFinite() && distance > 0 &&
    lightAzimuth.isFinite() && lightElevation in -90f..90f && state?.isBlank() != true

// As in P37.13, the haversine preserves tiny angular differences. Yaw is immaterial at either pole.
private fun angleCost(yaw: Float, pitch: Float, otherYaw: Float, otherPitch: Float): Double {
    val vertical = sin(Math.toRadians((pitch.toDouble() - otherPitch) / 2))
    if (abs(pitch) == 90f || abs(otherPitch) == 90f) return vertical * vertical
    val delta = Math.IEEEremainder(yaw.toDouble() % 360 - otherYaw.toDouble() % 360, 360.0)
    val horizontal = sin(Math.toRadians(delta / 2))
    val scale = cos(Math.toRadians(pitch.toDouble())) * cos(Math.toRadians(otherPitch.toDouble()))
    return vertical * vertical + scale * horizontal * horizontal
}
