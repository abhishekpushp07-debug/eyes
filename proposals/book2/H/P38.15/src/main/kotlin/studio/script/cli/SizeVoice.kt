package studio.script.cli

import java.io.IOException
import java.io.PrintStream
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.MediaBudget.Asset
import studio.script.compiler.report.VoiceWeight

/** Selected title plus all emitted .pack files keyed by their title-relative paths. */
internal fun sizeVoice(
    args: Array<String>,
    selected: TitleSource,
    files: Map<String, ByteArray>,
    output: PrintStream,
): Int {
    val reports by lazy {
        try {
            VoiceWeight.checkedReports(selected, files)
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }
    // checkedReports rejects the whole title. The first requested season need not be the one that failed.
    val numbers = selected.manifest.seasons.indices.map { it + 1 }.toSet()
    val invalid = "Invalid speech or media inventory for selected title"
    return compareSeasons(args, numbers, output, invalid) { reports?.get(it) }
}

/** Manifest identity, display ordinal and checked episode content hashes, including silent episodes. */
internal data class VoiceBinding(
    val title: String,
    val edition: Int,
    val season: String,
    val number: Int,
    val digests: Map<Int, String>,
)

internal data class VoicePack(
    val binding: VoiceBinding,
    val season: VoiceWeight.Season,
    val retainedAudio: Map<Int, Set<Asset>>,
)

internal data class VoiceSource(val binding: VoiceBinding, val expected: Map<Int, VoiceWeight.EpisodeMedia>)

private val hash = Regex("[0-9a-f]{64}")

/** Inputs must come from checked packs and independently bound source from one selected edition. */
internal fun sizeVoice(
    args: Array<String>,
    packs: Map<Int, VoicePack>,
    sources: Map<Int, VoiceSource>,
    output: PrintStream,
): Int {
    val first = packs.values.firstOrNull()?.binding
    val seen = mutableSetOf<String>()
    return compareSeasons(args, packs.keys, output) { number ->
        val pack = packs.getValue(number)
        val source = sources[number] ?: return@compareSeasons null
        val id = pack.binding
        if (packs.size != sources.size || id != source.binding || id.number != number ||
            id.title != first?.title || id.edition != first.edition || id.edition < 1 ||
            TitleId.of(id.title).getOrNull() == null || SeasonId.of(id.season).getOrNull() == null ||
            !seen.add(id.season) || id.digests.keys != pack.season.episodes.keys ||
            id.digests.values.any { !hash.matches(it) }
        ) return@compareSeasons null
        VoiceWeight.report(pack.season, pack.retainedAudio, source.expected)
    }
}

/** Compatibility for inventories with no measured voice paths. Unknown roles cannot be priced. */
internal fun sizeVoice(args: Array<String>, seasons: Map<Int, VoiceWeight.Season>, output: PrintStream): Int =
    compareSeasons(args, seasons.keys, output) { number ->
        val season = seasons.getValue(number)
        if (season.media.rows.any { row -> row.uses.any { it.kind == "voice" } }) null else VoiceWeight.report(season)
    }

private fun compareSeasons(
    args: Array<String>,
    numbers: Set<Int>,
    output: PrintStream,
    inventoryError: String? = null,
    report: (Int) -> String?,
): Int {
    if (args.toList() != listOf("size", "--voice")) {
        output.println("Usage: studioc size --voice")
        return 2
    }
    if (numbers.isEmpty() || numbers.any { it < 1 }) {
        output.println("Invalid season inventory")
        return 1
    }
    val reports = numbers.sorted().associateWith { number ->
        report(number) ?: run {
            output.println(inventoryError ?: "Invalid speech or media inventory or rates for season $number")
            return 1
        }
    }
    for ((number, text) in reports) {
        output.println("season $number")
        output.print(text)
    }
    return if (output.checkError()) 1 else 0
}
