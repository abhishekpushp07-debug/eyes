package studio.apps.evidence.`object`

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import studio.render.scene3d.api.ViewPose

/** Serialized session for one object. Switch only when both layers can be drawn and picked. */
internal class StateSwitch(
    private val asset: String,
    states: List<State>,
    pose: ViewPose,
    private var live: Boolean,
    private val reduceMotion: Boolean = false,
) : AutoCloseable {
    data class Still(val id: String, val pose: ViewPose)
    data class State(val id: String, val label: String, val stills: List<Still>)
    data class Choice(val id: String, val label: String)
    data class Layer(val pose: ViewPose, val still: String?)
    data class Frame(val asset: String, val shown: Layer, val incoming: Layer? = null, val fraction: Float = 0f)

    private val catalog = states.associate { state ->
        state.id to state.stills.filter { it.id.isNotBlank() && it.pose.state == state.id && it.pose.valid() }
    }
    private val initial = pose.state ?: states.firstOrNull()?.id
    private val valid = asset.isNotBlank() && pose.valid() && initial in catalog && states.size == catalog.size &&
        states.all { it.id.isNotBlank() && it.label.isNotBlank() } &&
        states.distinctBy { it.label.trim() }.size == states.size &&
        catalog.values.all { it.isNotEmpty() && it.distinctBy(Still::id).size == it.size }
    val choices = if (valid) states.map { Choice(it.id, it.label) } else emptyList()
    private var current = if (valid) Frame(asset, layer(pose.copy(state = initial))) else null
    private var dragging = false

    /** Supply a confirmed pose after orbit, light, zoom or paging through stills. */
    fun updatePose(pose: ViewPose): Boolean {
        val now = current ?: return false
        if (now.incoming != null || pose.state != now.shown.pose.state || !pose.valid()) return false
        current = Frame(asset, layer(pose))
        return true
    }

    fun select(id: String): Boolean {
        val now = current ?: return false
        if (id !in catalog) return false
        dragging = false
        val next = layer(now.shown.pose.copy(state = id))
        current = if (reduceMotion || id == now.shown.pose.state) Frame(asset, next) else Frame(asset, now.shown, next)
        return true
    }

    /** Elapsed time since selection. Duplicate and out-of-order frame ticks cannot rewind a wipe. */
    fun frame(elapsedMs: Long = 0): Frame? {
        val now = current ?: return null
        val incoming = now.incoming ?: return now
        if (!dragging) {
            val fraction = elapsedMs.coerceIn(0L, 220L) / 220f
            if (fraction == 1f) current = Frame(asset, incoming)
            else if (fraction > now.fraction) current = now.copy(fraction = fraction)
        }
        return current
    }

    /** Incoming pixels occupy [0, fraction). Reduced motion holds the old moment until release. */
    fun scrub(id: String, fraction: Float): Boolean {
        val now = current ?: return false
        if (id !in catalog || id == now.shown.pose.state || !fraction.isFinite()) return false
        val incoming = now.incoming?.takeIf { it.pose.state == id } ?: layer(now.shown.pose.copy(state = id))
        current = Frame(asset, now.shown, incoming, if (reduceMotion) 0f else fraction.coerceIn(0f, 1f))
        dragging = true
        return true
    }

    fun release(commit: Boolean) {
        if (!dragging) return
        val now = current ?: return
        current = Frame(asset, if (commit) now.incoming ?: now.shown else now.shown)
        dragging = false
    }

    /** Keep the gesture and question open on loss. No future frame needs the viewer. */
    fun useStills() {
        val now = current ?: return
        if (!live) return
        live = false
        current = Frame(asset, layer(now.shown.pose), now.incoming?.let { layer(it.pose) }, now.fraction)
    }

    fun pick(frame: Frame, x: Float, hit: (Layer) -> String?, submit: (String, String) -> Unit): Boolean {
        if (frame !== current || x !in 0f..1f) return false
        val visible = if (x < frame.fraction || frame.fraction == 1f) frame.incoming ?: frame.shown else frame.shown
        val hotspot = hit(visible) ?: return false
        if (hotspot.isBlank() || frame !== current) return false
        submit(asset, hotspot)
        return true
    }

    override fun close() {
        current = null
        dragging = false
    }

    private fun layer(target: ViewPose): Layer {
        if (live) return Layer(target, null)
        val nearest = catalog.getValue(checkNotNull(target.state)).minWith(
            compareBy<Still> { angle(target.yaw, target.pitch, it.pose.yaw, it.pose.pitch) }
                .thenBy { abs(target.distance.toDouble() - it.pose.distance) }
                .thenBy {
                    angle(target.lightAzimuth, target.lightElevation, it.pose.lightAzimuth, it.pose.lightElevation)
                }.thenBy { it.id },
        )
        return Layer(nearest.pose, nearest.id)
    }

    private fun ViewPose.valid() = yaw.isFinite() && pitch in -90f..90f && distance.isFinite() && distance > 0 &&
        lightAzimuth.isFinite() && lightElevation in -90f..90f

    // As in P37.13, rank viewing directions by haversine, ignoring yaw at either pole.
    private fun angle(yaw: Float, pitch: Float, otherYaw: Float, otherPitch: Float): Double {
        val v = sin(Math.toRadians((pitch.toDouble() - otherPitch) / 2))
        if (abs(pitch) == 90f || abs(otherPitch) == 90f) return v * v
        val delta = Math.IEEEremainder(yaw.toDouble() % 360 - otherYaw.toDouble() % 360, 360.0)
        val h = sin(Math.toRadians(delta / 2))
        return v * v + cos(Math.toRadians(pitch.toDouble())) * cos(Math.toRadians(otherPitch.toDouble())) * h * h
    }
}
