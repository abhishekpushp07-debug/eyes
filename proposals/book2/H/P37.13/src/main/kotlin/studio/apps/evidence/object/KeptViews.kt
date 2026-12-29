package studio.apps.evidence.`object`

import java.nio.ByteBuffer
import java.util.concurrent.CancellationException
import java.util.zip.CRC32
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import studio.render.scene3d.api.ViewPose

private const val LIMIT = 6
private const val FORMAT = 0x4B560001
private const val ENVELOPE_BYTES = 24
private const val POSE_BYTES = 24

/** Bind P37.02 methods to an exclusive offscreen viewer. A shared viewer must stay on stills. */
internal fun <V : Any> keptViewSnapshot(
    visible: V,
    offscreen: V?,
    pose: V.() -> ViewPose,
    restore: V.(ViewPose) -> Unit,
    snapshot: suspend V.(Int, Int) -> IntArray?,
): (suspend (ViewPose, Int, Int) -> IntArray?)? {
    if (offscreen == null || offscreen === visible) return null
    return { target, width, height ->
        offscreen.restore(target)
        if (offscreen.pose() != target) null
        else offscreen.snapshot(width, height)?.takeIf { offscreen.pose() == target }
    }
}

/** Player-local collection. The caller supplies stable pin and state numbers and the localized full-strip line. */
internal class KeptViews(
    private val catalogRevision: Int,
    stateNumbers: Map<String, Int>,
    private val fullLine: String,
    private val thumbnailBudgetBytes: Long = 0,
) {
    data class Still(val id: String, val pose: ViewPose)

    private data class Key(val pin: Long, val pose: ViewPose, val width: Int, val height: Int)
    private class Capture(val pin: Long, var stale: Boolean = false)
    private val thumbnails = LinkedHashMap<Key, IntArray>(LIMIT, 0.75f, true)
    private var pending: Capture? = null
    var thumbnailBytes = 0L
        private set

    private val codes = stateNumbers.toMap()
    private val names = codes.entries.associate { (name, code) -> code to name }
    private val pins = mutableMapOf<Long, MutableList<ViewPose>>()

    init {
        require(catalogRevision >= 0 && fullLine.isNotBlank() && thumbnailBudgetBytes >= 0)
        require(names.size == codes.size && codes.all { (name, code) -> name.isNotBlank() && code > 0 })
    }

    private fun valid(pose: ViewPose): Boolean =
        pose.yaw.isFinite() && pose.pitch in -90f..90f && pose.distance.isFinite() && pose.distance > 0f &&
            pose.lightAzimuth.isFinite() && pose.lightElevation in -90f..90f &&
            (pose.state == null || pose.state in codes)

    fun strip(pin: Long): List<ViewPose> = pins[pin].orEmpty().toList()

    /** Null means the pose was kept. A full strip returns the supplied line without evicting a view. */
    fun keep(pin: Long, pose: ViewPose): String? {
        require(valid(pose))
        val rows = pins.getOrPut(pin) { mutableListOf() }
        if (rows.size == LIMIT) return fullLine
        rows.add(pose)
        return null
    }

    fun remove(pin: Long, index: Int): Boolean {
        val rows = pins[pin] ?: return false
        if (index !in rows.indices) return false
        rows.removeAt(index)
        trimThumbnails(pin)
        if (rows.isEmpty()) pins.remove(pin)
        return true
    }

    fun restore(pin: Long, index: Int, easeTo: (ViewPose) -> Unit): Boolean {
        val target = pins[pin]?.getOrNull(index) ?: return false
        easeTo(target)
        return true
    }

    fun restoreStill(pin: Long, index: Int, stills: Iterable<Still>, open: (Still) -> Unit): Boolean {
        val target = nearestStill(pin, index, stills) ?: return false
        open(target)
        return true
    }

    /** Invalidate in-flight work without releasing its reservation until snapshot returns. */
    fun trimThumbnails(pin: Long? = null) {
        pending?.takeIf { pin == null || it.pin == pin }?.stale = true
        val entries = thumbnails.entries.iterator()
        while (entries.hasNext()) {
            val entry = entries.next()
            if (pin != null && entry.key.pin != pin) continue
            thumbnailBytes -= entry.value.size.toLong() * Int.SIZE_BYTES
            entries.remove()
        }
    }

    /** Serialized host. Snapshot transfers ownership. Draw borrows pixels read-only until it returns. */
    suspend fun drawThumbnail(
        pin: Long,
        index: Int,
        width: Int,
        height: Int,
        stills: Iterable<Still>,
        snapshot: (suspend (ViewPose, Int, Int) -> IntArray?)?,
        draw: (IntArray) -> Unit,
        drawStill: (Still) -> Unit,
    ): Boolean {
        val target = pins[pin]?.getOrNull(index) ?: return false
        if (width <= 0 || height <= 0) return false
        fun fallback() = restoreStill(pin, index, stills, drawStill)
        if (snapshot == null) return fallback()
        val key = Key(pin, target, width, height)
        thumbnails[key]?.let {
            draw(it)
            return true
        }
        val count = width.toLong() * height
        if (pending != null || count > Int.MAX_VALUE || count > thumbnailBudgetBytes / Int.SIZE_BYTES) {
            return fallback()
        }
        val bytes = count * Int.SIZE_BYTES
        while (thumbnailBytes > thumbnailBudgetBytes - bytes) {
            val oldest = thumbnails.entries.first()
            thumbnailBytes -= oldest.value.size.toLong() * Int.SIZE_BYTES
            thumbnails.remove(oldest.key)
        }
        val capture = Capture(pin)
        pending = capture
        val pixels = try {
            snapshot(target, width, height)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } finally {
            pending = null
        }
        if (capture.stale) return false
        if (pixels == null || pixels.size != count.toInt()) return fallback()
        thumbnails[key] = pixels
        thumbnailBytes += bytes
        draw(pixels)
        return true
    }

    /** Match state first. Compare viewing directions on the unit sphere, then zoom, light and stable id. */
    fun nearestStill(pin: Long, index: Int, stills: Iterable<Still>): Still? {
        val target = pins[pin]?.getOrNull(index) ?: return null
        return stills.asSequence()
            .filter { it.pose.state == target.state && it.id.isNotBlank() && valid(it.pose) }
            .minWithOrNull(
                compareBy<Still> { separation(target.yaw, target.pitch, it.pose.yaw, it.pose.pitch) }
                    .thenBy { abs(target.distance.toDouble() - it.pose.distance) }
                    .thenBy {
                        separation(
                            target.lightAzimuth,
                            target.lightElevation,
                            it.pose.lightAzimuth,
                            it.pose.lightElevation,
                        )
                    }.thenBy { it.id },
            )
    }

    /** Big-endian header, five floats and one stable state number per pose, then a checksum. */
    fun save(pin: Long): ByteArray {
        val rows = pins[pin].orEmpty()
        val out = ByteBuffer.allocate(ENVELOPE_BYTES + POSE_BYTES * rows.size)
        out.putInt(FORMAT).putLong(pin).putInt(catalogRevision).putInt(rows.size)
        for (pose in rows) {
            out.putFloat(pose.yaw).putFloat(pose.pitch).putFloat(pose.distance)
            out.putInt(pose.state?.let(codes::getValue) ?: 0)
            out.putFloat(pose.lightAzimuth).putFloat(pose.lightElevation)
        }
        out.putInt(checksum(out.array()))
        return out.array()
    }

    /** Replace exactly one pin only after the entire record validates. */
    fun load(pin: Long, bytes: ByteArray): Boolean {
        if (bytes.size !in ENVELOPE_BYTES..(ENVELOPE_BYTES + LIMIT * POSE_BYTES)) return false
        val input = ByteBuffer.wrap(bytes.copyOf())
        if (input.int != FORMAT || input.long != pin || input.int != catalogRevision) return false
        val count = input.int
        if (count !in 0..LIMIT || input.capacity() != ENVELOPE_BYTES + count * POSE_BYTES) return false
        if (input.getInt(input.capacity() - Int.SIZE_BYTES) != checksum(input.array())) return false
        val rows = mutableListOf<ViewPose>()
        repeat(count) {
            val yaw = input.float
            val pitch = input.float
            val distance = input.float
            val code = input.int
            val state = if (code == 0) null else names[code] ?: return false
            val pose = ViewPose(yaw, pitch, distance, state, input.float, input.float)
            if (!valid(pose)) return false
            rows.add(pose)
        }
        trimThumbnails(pin)
        if (rows.isEmpty()) pins.remove(pin) else pins[pin] = rows
        return true
    }

    private fun checksum(bytes: ByteArray): Int =
        CRC32().apply { update(bytes, 0, bytes.size - Int.SIZE_BYTES) }.value.toInt()
}

// The haversine is monotonic in the angle and remains accurate near coincident directions.
private fun separation(yaw: Float, pitch: Float, otherYaw: Float, otherPitch: Float): Double {
    val vertical = sin(Math.toRadians((pitch.toDouble() - otherPitch) / 2))
    if (abs(pitch) == 90f || abs(otherPitch) == 90f) return vertical * vertical
    val delta = Math.IEEEremainder(yaw.toDouble() % 360 - otherYaw.toDouble() % 360, 360.0)
    val horizontal = sin(Math.toRadians(delta / 2))
    val scale = cos(Math.toRadians(pitch.toDouble())) * cos(Math.toRadians(otherPitch.toDouble()))
    return vertical * vertical + scale * horizontal * horizontal
}
