package studio.script.compiler.assets

import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Arrays

internal enum class ClipKind(val seconds: Int, val sides: Set<Int>) {
    CLIP(90, setOf(540, 360)),
    FILM(120, setOf(540)),
}

internal data class ClipFacts(
    val width: Int,
    val height: Int,
    val headerBytes: Int,
    val codec: String,
    val frameCount: Int,
    val fps: Int,
    val maxGapFrames: Int,
) {
    val durationMs get() = (frameCount * 1000L + fps - 1) / fps
}

internal data class ClipCheck(
    val facts: Map<Int, ClipFacts> = emptyMap(),
    val error: String? = null,
    val warning: String? = null,
)

// From P48.06 consume_outputs and its pinned movie row. Only synthetic files starting with one moov.
internal data class IntakeMovie(
    val file: ByteArray,
    val fileBytes: Long,
    val fileSha256: String,
    val width: Int,
    val height: Int,
    val codec: String,
    val cfr: Boolean,
    val frameCount: Int,
    val fps: Int,
    val keyframes: List<Int>,
) {
    fun matches(header: ByteArray): Boolean {
        if (fileBytes != file.size.toLong() || header.size > file.size) return false
        val snapshot = file.copyOf()
        return Arrays.equals(snapshot, 0, header.size, header, 0, header.size) && snapshot.sha256() == fileSha256
    }
}

private fun ByteArray.sha256() = MessageDigest.getInstance("SHA-256").digest(this).toHexString()

// Restricted synthetic ISO BMFF hierarchy. Every child is bounded by its own parent.
private fun ByteBuffer.children(vararg names: String): Map<String, ByteBuffer> {
    val boxes = mutableMapOf<String, ByteBuffer>()
    while (hasRemaining()) {
        val size = int
        val type = String(ByteArray(4).also { get(it) }, Charsets.ISO_8859_1)
        require(size >= 8 && size - 8 <= remaining() && type in names && type !in boxes)
        boxes[type] = slice(position(), size - 8)
        position(position() + size - 8)
    }
    require(boxes.size == names.size)
    return boxes
}

private fun ByteBuffer.full(): ByteBuffer = apply { require(int == 0) }

private fun readFacts(bytes: ByteArray, side: Int, seconds: Int, accepted: IntakeMovie?): ClipFacts {
    val media = ByteBuffer.wrap(bytes).children("moov").getValue("moov")
        .children("trak").getValue("trak").children("mdia").getValue("mdia")
        .children("mdhd", "hdlr", "minf")
    val mdhd = media.getValue("mdhd").full()
    require(mdhd.remaining() == 20)
    val timescale = mdhd.getInt(12)
    val duration = mdhd.getInt(16).toUInt().toLong()
    val handler = media.getValue("hdlr").full()
    require(handler.remaining() >= 20 && handler.getInt(8) == 0x76696465) // vide
    val tables = media.getValue("minf").children("stbl").getValue("stbl")
        .children("stsd", "stts", "stsz", "stss")
    val entries = tables.getValue("stsd").full()
    require(entries.int == 1)
    val avc = entries.children("avc1").getValue("avc1")
    require(avc.remaining() == 78)
    val width = avc.getShort(24).toInt() and 65535
    val height = avc.getShort(26).toInt() and 65535
    require(minOf(width, height) == side) { "ASSET_CLIP_SIZE" }

    val sizes = tables.getValue("stsz").full()
    val fixedSize = sizes.int
    val count = sizes.int
    require(count in 1..seconds * 1000 && fixedSize >= 0) { "ASSET_CLIP_DURATION" }
    require(sizes.remaining() == if (fixedSize == 0) 4 * count else 0)
    while (sizes.hasRemaining()) require(sizes.int > 0)
    val timing = tables.getValue("stts").full()
    val runs = timing.int
    require(runs in 1..count && timing.remaining() == runs * 8)
    val delta = timing.getInt(timing.position() + 4)
    require(delta > 0 && timescale % delta == 0 && timescale / delta in 1..1000) { "ASSET_CLIP_RATE" }
    val fps = timescale / delta
    var frames = 0L
    repeat(runs) {
        val n = timing.int
        require(n > 0 && timing.int == delta) { "ASSET_CLIP_RATE" }
        frames += n
    }
    require(frames == count.toLong() && frames * delta == duration && count <= seconds * fps) {
        "ASSET_CLIP_DURATION"
    }
    if (accepted != null) {
        require(accepted.width == width && accepted.height == height) { "ASSET_CLIP_SIZE" }
        require(accepted.codec == "H.264") { "ASSET_CLIP_HEADER" }
        require(accepted.cfr && accepted.fps == fps) { "ASSET_CLIP_RATE" }
        require(accepted.frameCount == count) { "ASSET_CLIP_DURATION" }
    }

    val sync = tables.getValue("stss").full()
    val keys = sync.int
    require(keys in 1..count && sync.remaining() == 4 * keys) { "ASSET_CLIP_KEYFRAMES" }
    require(accepted == null || accepted.keyframes.size == keys) { "ASSET_CLIP_KEYFRAMES" }
    var previous = 0
    var gap = 0
    repeat(keys) {
        val sample = sync.int
        require(sample in previous + 1..count && (previous != 0 || sample == 1)) { "ASSET_CLIP_KEYFRAMES" }
        require(accepted == null || accepted.keyframes[it] == sample - 1) { "ASSET_CLIP_KEYFRAMES" }
        if (previous != 0) gap = maxOf(gap, sample - previous)
        previous = sample
    }
    // Sync indices start at one. Include the last visible frame in the P48.05 seek bound.
    gap = maxOf(gap, count - previous)
    require(2 * gap <= fps) { "ASSET_CLIP_KEYFRAMES" }
    return ClipFacts(width, height, bytes.size, "H.264", count, fps, gap)
}

internal fun checkClip(
    kind: ClipKind,
    headers: Map<Int, ByteArray>,
    provenance: ClipProvenance?,
    release: Boolean,
    accepted: Map<Int, IntakeMovie>? = null,
): ClipCheck {
    if (headers.keys != kind.sides || accepted != null && accepted.keys != kind.sides) {
        return ClipCheck(error = "ASSET_CLIP_SIZES")
    }
    val facts = mutableMapOf<Int, ClipFacts>()
    val digests = mutableMapOf<Int, String>()
    for (side in kind.sides) {
        val bytes = headers.getValue(side)
        if (bytes.size > 2_000_000) return ClipCheck(error = "ASSET_CLIP_HEADER")
        val snapshot = bytes.copyOf()
        val movie = accepted?.getValue(side)
        if (movie != null && !movie.matches(snapshot)) return ClipCheck(error = "ASSET_CHECKSUM_MISMATCH")
        facts[side] = try {
            readFacts(snapshot, side, kind.seconds, movie)
        } catch (e: IllegalArgumentException) {
            return ClipCheck(error = e.message?.takeIf { it.startsWith("ASSET_") } ?: "ASSET_CLIP_HEADER")
        } catch (_: BufferUnderflowException) {
            return ClipCheck(error = "ASSET_CLIP_HEADER")
        }
        digests[side] = snapshot.sha256()
    }
    if (facts.values.map { it.frameCount to it.fps }.distinct().size != 1) {
        return ClipCheck(error = "ASSET_CLIP_SIZES_DISAGREE")
    }
    if (provenance == null) {
        return if (release) ClipCheck(error = "ASSET_PROVENANCE_MISSING")
        else ClipCheck(facts, warning = "ASSET_PROVENANCE_MISSING")
    }
    return provenance.failure(digests)?.let { ClipCheck(error = it) } ?: ClipCheck(facts)
}
