package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.read.TitleSource
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.nameWithoutExtension

/**
 * What is installed with the game. The season is the law: on average so much for each episode. One of them alone may weigh
 * more, within its own limit. Large films come another way and are not weighed here.
 */
internal fun installedLimits(
    source: TitleSource,
    files: List<AssetFile>,
): List<Problem> {
    fun over(
        what: String,
        some: List<AssetFile>,
        limit: Long,
    ): Problem? {
        val size = some.sumOf { it.size }
        val message = "$what weigh $size bytes, over the $limit bytes they may have"
        return if (size > limit) Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, message) else null
    }

    val installed = files.filterNot { it.large }
    val episodes = source.manifest.seasons.sumOf { it.episodes.size }
    val season = if (episodes > ZERO) over("The media of the season", installed, AVERAGE * episodes) else null
    val each =
        installed.groupBy { episode.find(it.path)?.value }.minus(null).flatMap { (folder, own) ->
            val name = "episode " + folder?.filter(Char::isDigit)
            listOf(
                over("The media of $name", own, EPISODE_BYTES),
                over("The films of $name", own.filter { it.kind == "clip" }, FILMS_BYTES),
            )
        }
    return (each + season).filterNotNull()
}

private val episode = Regex("/e[0-9]+/")

/** A player loads a place whole, so model, views and coordinates share one limit. The heaviest file is named. */
internal fun placeLimits(
    dir: Path,
    files: List<Path>,
    problems: MutableList<Problem>,
) {
    val names = files.filter { it.extension != "webp" }.map { it.nameWithoutExtension }
    val places =
        files.groupBy { file ->
            val name = file.nameWithoutExtension
            names.filter { name == it || name.startsWith("$it-") }.maxByOrNull { it.length } ?: name
        }
    for (parts in places.values) {
        val size = parts.sumOf(Files::size)
        val heaviest = dir.relativize(parts.maxBy(Files::size)).invariantSeparatorsPathString
        if (size > PLACE_BYTES) problems.add(tooLarge(SourceRef(heaviest, FIRST), size, PLACE_BYTES, "bytes"))
    }
}

internal fun byteLimit(
    kind: String,
    path: String,
): Long =
    when (kind) {
        "image" -> PHOTO_BYTES
        "cue" -> CUE_BYTES
        "model" -> MODEL_BYTES
        "clip" -> if (path.endsWith(".large.mp4")) LARGE_CLIP_BYTES else CLIP_BYTES
        else -> MAX_ASSET_BYTES
    }

internal fun invalidMedia(ref: SourceRef) =
    Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, "Unreadable asset or invalid media header", ref)

internal fun fileLimits(
    file: AssetFile,
    files: List<AssetFile>,
    problems: MutableList<Problem>,
) {
    val f = file.facts
    val ref = SourceRef(file.path, FIRST)
    val side = maxOf(f.width, f.height).toLong()
    val sideLimit = if (file.kind == "view") VIEW_SIDE else SIDE
    if (side > sideLimit) problems.add(tooLarge(ref, side, sideLimit, "pixels"))
    if (file.kind == "model" && f.triangles > TRIANGLES) {
        problems.add(tooLarge(ref, f.triangles.toLong(), TRIANGLES, "triangles"))
    }
    if (file.kind == "voice" || file.kind == "bench") soundProblem(file, ref)?.let(problems::add)
    if (file.kind == "depth") {
        val image = files.find { it.path == file.path.removeSuffix(".depth.webp") + ".webp" }?.facts
        if (image?.width != f.width * HALF || image.height != f.height * HALF) problems.add(invalidMedia(ref))
    }
}

/** A voice is mono. A bench may keep its layers in step as channels of one file, so its rate counts per channel. */
private fun soundProblem(
    file: AssetFile,
    ref: SourceRef,
): Problem? {
    val f = file.facts
    val limit = RATE * f.channels
    return when {
        f.durationMs <= ZERO || (file.kind == "voice" && f.channels != MONO) -> invalidMedia(ref)
        file.size * BITS > f.durationMs * limit -> tooLarge(ref, file.size * BITS / f.durationMs, limit, "kbps")
        else -> null
    }
}

internal fun tooLarge(
    ref: SourceRef,
    n: Long,
    limit: Long,
    unit: String,
) = Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, "$n $unit exceeds $limit $unit", ref)

private const val ZERO = 0
private const val FIRST = 1
private const val MONO = 1
private const val BITS = 8
private const val HALF = 2
private const val RATE = 48L
private const val SIDE = 2048L
private const val VIEW_SIDE = 4096L
private const val TRIANGLES = 20_000L
private const val PHOTO_BYTES = 450L * 1024
private const val CUE_BYTES = 120L * 1024
private const val MODEL_BYTES = 1024L * 1024
private const val PLACE_BYTES = 3_000_000L
private const val CLIP_BYTES = 8 * MODEL_BYTES
private const val LARGE_CLIP_BYTES = 24 * MODEL_BYTES
private const val AVERAGE = 8 * MODEL_BYTES
private const val EPISODE_BYTES = 16 * MODEL_BYTES
private const val FILMS_BYTES = 8 * MODEL_BYTES
internal const val MAX_ASSET_BYTES = 64 * MODEL_BYTES
