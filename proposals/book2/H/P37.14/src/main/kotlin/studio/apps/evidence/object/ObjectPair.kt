package studio.apps.evidence.`object`

import kotlin.math.cos
import studio.render.scene3d.api.ViewPose

/** One serialized viewer session. Each live estimate is incremental over the two stills and shared rig. */
internal class ObjectPair(
    upper: Item,
    lower: Item,
    private val tier: Tier,
    private val baselineBytes: Long,
) {
    enum class Tier { Reference, Mid, Floor }
    enum class Side { Upper, Lower }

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

    private val items = listOf(upper, lower).map { it.copy(stills = it.stills.toList()) }
    private val poses = arrayOf(upper.pose, lower.pose.copy(
        lightAzimuth = upper.pose.lightAzimuth,
        lightElevation = upper.pose.lightElevation,
    ))
    private val valid = items.map {
        val pose = it.pose
        it.asset.isNotBlank() && it.metres.isFinite() && it.metres > 0 && pose.yaw.isFinite() &&
            pose.pitch in -90f..90f && pose.distance.isFinite() && pose.distance > 0 &&
            pose.lightAzimuth.isFinite() && pose.lightElevation in -90f..90f
    }
    private val longest = maxOf(upper.metres, lower.metres)
    private var active = Side.Upper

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

    /** Upper first. A non-live frame with no matching still is unavailable, never an unrelated state. */
    fun frames(spanPx: Double): List<Frame> {
        val limit = 110L * 1024 * 1024
        var remaining = if (baselineBytes in 0L until limit) limit - baselineBytes else 0L
        var liveCount = 0
        val live = BooleanArray(2)
        for (i in intArrayOf(active.ordinal, 1 - active.ordinal)) {
            if (tier == Tier.Floor || (tier == Tier.Mid && liveCount == 1)) break
            if (!valid[i]) continue
            val bytes = items[i].liveBytes ?: continue
            if (bytes in 1L until remaining) {
                live[i] = true
                remaining -= bytes
                liveCount++
            }
        }
        return items.mapIndexed { i, item ->
            val pose = poses[i]
            val still = if (live[i] || !valid[i]) null else item.stills.asSequence()
                .filter { it.id.isNotBlank() && it.pose.state == pose.state && it.pose.yaw.isFinite() &&
                    it.pose.pitch in -90f..90f }
                .minWithOrNull(compareBy<Still> { angleCost(pose, it.pose) }.thenBy { it.id })?.id
            val span = if (valid[i] && longest.isFinite() && spanPx.isFinite() && spanPx > 0) {
                spanPx * (item.metres / longest)
            } else 0.0
            Frame(item.asset, pose, span, live[i], still)
        }
    }

    /** Pick the displayed frame before a Mid touch changes its renderer. */
    fun pick(side: Side, spanPx: Double, hit: (Frame) -> String?, submit: (String, String) -> Unit) {
        val frame = frames(spanPx)[side.ordinal]
        if (frame.spanPx <= 0 || (!frame.live && frame.still == null)) return
        val hotspot = hit(frame)
        touch(side)
        if (!hotspot.isNullOrBlank()) submit(frame.asset, hotspot)
    }
}

// Squared chord distance up to a constant, using degrees and handling the yaw seam.
private fun angleCost(a: ViewPose, b: ViewPose): Double {
    val dy = Math.toRadians(a.yaw.toDouble() % 360 - b.yaw.toDouble() % 360)
    val x = Math.toRadians(a.pitch.toDouble())
    val y = Math.toRadians(b.pitch.toDouble())
    return 1 - cos(x - y) + cos(x) * cos(y) * (1 - cos(dy))
}
