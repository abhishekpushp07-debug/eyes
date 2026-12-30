package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.assets.MediaLimit
import studio.script.compiler.read.TitleSource
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.nameWithoutExtension

/**
 * What the media of a title may weigh, by the one table [MediaLimit]. Films are weighed apart, and the small and the large
 * size of them apart from each other, so that no film can use up the room of the pictures. The season holds three sums, on
 * average for each episode, and one episode alone may weigh a little more in what is no film.
 */
internal fun mediaLimits(
    source: TitleSource,
    files: List<AssetFile>,
): List<Problem> {
    val episodes = source.manifest.seasons.sumOf { it.episodes.size }
    val each =
        files.groupBy { episode.find(it.path)?.value }.minus(null).flatMap { (folder, own) ->
            own.over("episode " + folder?.filter(Char::isDigit), MediaLimit.EPISODE, ONE)
        }
    return each + if (episodes > ZERO) files.over("the season", MediaLimit.SEASON, episodes) else emptyList()
}

private fun List<AssetFile>.over(
    whose: String,
    plain: MediaLimit,
    episodes: Int,
): List<Problem> {
    val (films, others) = partition { it.kind == "clip" }
    val (large, small) = films.partition { it.large }
    val sums =
        listOf(
            Triple("Everything but the films", others, plain),
            Triple("The small films", small, MediaLimit.SMALL_FILMS),
            Triple("The large films", large, MediaLimit.LARGE_FILMS),
        )
    return sums.mapNotNull { (what, some, wall) ->
        val size = some.sumOf { it.size }
        val limit = wall.bytes * episodes
        val heaviest = some.sortedByDescending { it.size }.take(HEAVIEST).joinToString { it.path }
        val message = "$what of $whose: $size bytes, and at most $limit may be there. Heaviest: $heaviest"
        if (size > limit) Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, message) else null
    }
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
        if (size >
            MediaLimit.PLACE.bytes
        ) {
            problems.add(tooLarge(SourceRef(heaviest, FIRST), size, MediaLimit.PLACE.bytes, "bytes"))
        }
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
        "clip" -> (if (path.endsWith(".large.mp4")) MediaLimit.FILM else MediaLimit.SMALL_FILMS).bytes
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
private const val ONE = 1
private const val HEAVIEST = 3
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
internal const val MAX_ASSET_BYTES = 64 * MODEL_BYTES
