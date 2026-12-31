package studio.script.compiler.bind

import kotlin.math.hypot
import studio.script.compiler.assets.ClipFacts
import studio.script.compiler.assets.ClipKind

internal enum class ClipAnchor { MESSAGE, FILE, PIN }
internal data class ClipCapture(val made: String, val sent: String, val device: String)
internal data class RegionSample(val frame: Int, val coords: List<Double>)

internal data class ClipRegion(
    val id: String,
    val shape: String,
    val samples: List<RegionSample>,
    val altLabel: String? = null,
) {
    /** Validated samples have the same coordinate order. Nothing is visible outside the span. */
    fun at(frame: Int): Region? {
        val found = samples.binarySearchBy(frame) { it.frame }
        if (found >= 0) return Region(id, shape, samples[found].coords, altLabel)
        val next = -found - 1
        if (next == 0 || next == samples.size) return null
        val a = samples[next - 1]
        val b = samples[next]
        val t = (frame - a.frame).toDouble() / (b.frame - a.frame)
        return Region(id, shape, a.coords.zip(b.coords) { x, y -> x + (y - x) * t }, altLabel)
    }
}

internal data class ClipBinding(
    val id: String,
    val anchor: ClipAnchor,
    val at: String,
    val asset: String,
    val poster: String,
    val capture: ClipCapture,
    val spoken: Boolean,
    val regions: List<ClipRegion>,
) {
    /** Inputs are resolved anchors and the verified small variant from P48.07. */
    fun problem(small: ClipFacts, minTouchPx: Int): String? {
        require(minTouchPx > 0)
        if (!clipId.matches(id) || listOf(at, asset, poster, capture.made, capture.sent, capture.device)
                .any { it.isBlank() }) return "BIND_CLIP"
        if (minOf(small.width, small.height) != 360 || small.fps !in 1..1000 ||
            small.frameCount !in 1..90 * small.fps) return "BIND_CLIP_SIZE"
        if (regions.distinctBy { it.id }.size != regions.size) return "BIND_CLIP_REGION"
        for (region in regions) {
            val samples = region.samples
            if (samples.size < 2 || samples.any { it.frame !in 0 until small.frameCount } ||
                samples.zipWithNext().any { (a, b) -> a.frame >= b.frame }) return "BIND_CLIP_TIME"
            if (region.shape !in setOf("rect", "polygon") ||
                samples.any { it.coords.size != samples.first().coords.size }) return "BIND_CLIP_REGION"
        }
        if (regions.isEmpty()) return null
        for (frame in 0 until small.frameCount) {
            val visible = regions.mapNotNull { it.at(frame) }
            Geometry.validate(visible)?.let { return it.name }
            if (visible.any { !it.largeEnough(small, minTouchPx) }) return "BIND_CLIP_REGION_TINY"
        }
        return null
    }
}

internal val clipId = Regex("[a-zA-Z0-9_-]+")

// Compare size in source pixels, including narrow diagonal polygons whose bounding box is misleading.
private fun Region.largeEnough(small: ClipFacts, minPx: Int): Boolean {
    if (shape == "rect") return coords[2] * small.width >= minPx && coords[3] * small.height >= minPx
    val points = coords.chunked(2).map { (x, y) -> x * small.width to y * small.height }
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        val dx = b.first - a.first
        val dy = b.second - a.second
        val length = hypot(dx, dy)
        if (length == 0.0) continue
        val projections = points.map { (x, y) -> (x * dy - y * dx) / length }
        if (projections.max() - projections.min() < minPx) return false
    }
    return true
}

/** In-memory writer input. Supply a P42.02 allocator scoped to the whole episode. */
internal fun ClipBinding.words(
    durationMs: Long,
    words: String?,
    seen: String?,
    release: Boolean,
    allocate: (List<ClipLine>) -> List<String>,
): ClipWords {
    if (!clipId.matches(id)) return ClipWords(error = "BIND_CLIP")
    if (durationMs !in 1L..ClipKind.CLIP.seconds * 1000L) return ClipWords(error = "BIND_CLIP_TIME")
    val rows = timedRows(durationMs, words, seen, spoken) { return ClipWords(error = it) }
    val missingSpeech = spoken && rows.none { it.kind == ClipLineKind.SPEECH }
    val owed = buildList {
        if (missingSpeech) add("clips/$id.words.txt")
        if (seen.isNullOrBlank()) add("clips/$id.seen.txt")
    }
    if (release && owed.isNotEmpty()) {
        return ClipWords(owed = owed, error = if (missingSpeech) "CLIP_WORDS_MISSING" else "CLIP_SEEN_MISSING")
    }
    val keys = allocate(rows.toList())
    if (keys.size != rows.size || keys.toSet().size != keys.size || keys.any { it.isBlank() }) {
        return ClipWords(owed = owed, error = "CLIP_TEXT_KEY")
    }
    return ClipWords(rows.zip(keys, ::KeyedLine), owed)
}
