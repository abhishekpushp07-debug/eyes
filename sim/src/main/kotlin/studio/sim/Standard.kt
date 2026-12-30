package studio.sim

import studio.kernel.SourceRef
import studio.script.compiler.emit.AssetFile
import studio.script.model.ir.EpisodePack
import studio.script.model.story.EpisodeStandard
import studio.script.model.story.FilmTable
import java.util.Locale

/** One episode in numbers: how it runs, and what it shows and plays. */
internal data class EpisodeNumbers(
    val ways: EpisodeWays,
    val sounds: Int = 0,
    val pictures: Int = 0,
    val bytes: Long = 0,
) {
    val minutes: Double get() = ways.ms / MINUTE
    val soundsAnHour: Double get() = sounds * HOUR / minutes
    val picturesAnHour: Double get() = pictures * HOUR / minutes
    val megabytes: Double get() = bytes / MEGABYTE

    private companion object {
        const val MINUTE = 60_000.0
        const val HOUR = 60
        const val MEGABYTE = 1_000_000.0
    }
}

/** Played on the road of somebody who is right at once, in this episode and in those before it. */
internal fun CompiledInputs.numbers(
    episode: Int,
    files: List<AssetFile>,
): EpisodeNumbers? {
    val pack = episodes[episode.dec()]
    val carry = carryInto(episode) ?: return null
    return SessionClock(title, pack, carry).use { EpisodeWalk(it).ways() }?.let { pack.numbers(it, files) }
}

/** The same with a way that is already walked. Of [files] only those count that the episode names. */
internal fun EpisodePack.numbers(
    ways: EpisodeWays,
    files: List<AssetFile>,
): EpisodeNumbers {
    val shown = header.assetRefs
    val used = files.filter { file -> shown.any { it.kind == file.kind && file.matches(it.id) } }
    // Its poster and its sheet of stills are parts of a film. He sees one film, not three pictures.
    val stills =
        FilmTable.TABLE
            .of(this)
            ?.films
            .orEmpty()
            .flatMap { listOf(it.stills.poster, it.stills.strip.sheet) }
    val seen = shown.filter { ref -> stills.none { it.value == ref.id } }
    val (sounds, pictures) = listOf(SOUNDS, PICTURES).map { kinds -> seen.count { it.kind in kinds } }
    return EpisodeNumbers(ways, sounds, pictures, used.sumOf { it.size })
}

/** One number outside what the title asks for, and the way whose lines take the time. */
internal data class Outside(
    val text: String,
    val way: Way? = null,
)

internal fun EpisodeStandard.findings(episode: EpisodeNumbers): List<Outside> =
    listOfNotNull(
        first?.let { late(episode.ways.first, it) },
        quiet?.let { limit -> episode.ways.quiet.over(limit, "without a question") },
        band(episode.minutes, minutes, "minutes"),
        band(episode.soundsAnHour, sounds, "sounds an hour"),
        band(episode.picturesAnHour, pictures, "pictures an hour"),
        megabytes?.let { band(episode.megabytes, listOf(NOTHING, it), "MB") },
    )

private fun late(
    way: Way?,
    limit: Int,
): Outside? =
    if (way ==
        null
    ) {
        Outside("nobody asks him anything, the standard is $limit s")
    } else {
        way.over(limit, "to the first question")
    }

private fun Way.over(
    limit: Int,
    what: String,
): Outside? = Outside("${ms.seconds()} s $what, the standard is at most $limit s", this).takeIf { ms > limit * SECOND }

private fun band(
    value: Double,
    ends: List<Int>,
    what: String,
): Outside? {
    if (ends.isEmpty() || value in ends.first().toDouble()..ends.last().toDouble()) return null
    return Outside("${value.short()} $what, the standard is ${ends.first()} to ${ends.last()}")
}

/**
 * What the writer reads. Only a first episode that asks too late is a fault, and one that never reaches its end;
 * everything else is his to decide.
 */
public class StandardReport internal constructor(
    standard: EpisodeStandard,
    episodes: List<EpisodeNumbers?>,
    refs: List<List<SourceRef>>,
) {
    public val late: Boolean =
        null in episodes ||
            (standard.first?.let { limit -> episodes.firstOrNull()?.let { late(it.ways.first, limit) } } != null)

    public val lines: List<String> =
        episodes.flatMapIndexed { index, episode ->
            if (episode ==
                null
            ) {
                return@flatMapIndexed listOf("Episode ${index.inc()}: does not reach its end. Run studioc sim.")
            }
            listOf("Episode ${index.inc()}: ${episode.told()}") +
                standard.findings(episode).flatMap { finding ->
                    listOf("  ${finding.text}") +
                        finding.way
                            ?.dearest
                            .orEmpty()
                            .map { "    ${it.report(refs[index])}" }
                }
        }

    private fun EpisodeNumbers.told(): String =
        listOf(
            ways.first?.let { "${it.ms.seconds()} s to the first question" } ?: "no question",
            "at most ${ways.quiet.ms.seconds()} s without one",
            "${minutes.short()} minutes",
            "$sounds sounds",
            "$pictures pictures",
            "${megabytes.short()} MB",
        ).joinToString(", ")
}

private fun Double.short() = "%.1f".format(Locale.ROOT, this)

private const val NOTHING = 0
private const val SECOND = 1000
private val SOUNDS = setOf("voice", "cue", "bench")
private val PICTURES = setOf("image", "clip", "place", "model")
